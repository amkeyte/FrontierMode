package com.arryn.satchel.common.monitor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * One side's record of what used its thread's time. Satchel opens an item where it starts a piece of work and closes it
 * when the work returns; the game's own sections and counts are given to it as they happen; the server's hooks tell it
 * when a tick starts, when the thread waits and when it sleeps. It writes the slow tick line and the minute line to the
 * log it was given, and keeps the last {@link MonitorRules#MINUTE_TICKS} ticks for {@link #report}.
 *
 * <p>
 * Every moment is charged once, to the innermost item or section open. A section the game opens inside an item belongs
 * to the item. The monitor watches and changes nothing it measures. It is used by one thread, the one that calls
 * {@link #tickStarted}, and does nothing on any other, until {@link #stopped} lets that thread go; it is given its clock,
 * so a test controls time.
 */
public final class Monitor {

    private record Gauge(String name, LongSupplier value) {}

    private final LongSupplier clock;
    private final LongSupplier gcNanos;
    private final Consumer<String> log;

    private final List<MonitorItem> all = new ArrayList<>();
    private final Map<String, MonitorItem> satchelItems = new HashMap<>();
    private final Map<String, MonitorItem> measureItems = new HashMap<>();
    private final MonitorItem root = new MonitorItem(MonitorItem.Kind.GAME, "");
    private final MonitorWindow window = new MonitorWindow(all);
    private final List<MonitorItem> touched = new ArrayList<>();
    private final List<Gauge> gauges = new ArrayList<>();
    private MonitorItem otherSatchel;
    private MonitorItem otherMeasure;
    private MonitorItem otherSection;

    // What is open, innermost last. A frame's own time is what it has used with nothing inside it open.
    private MonitorItem[] stack = new MonitorItem[32];
    private long[] own = new long[32];
    private int[] ignored = new int[32];
    private int depth;
    private int satchelOpen;
    private int sectionsOpen;
    private boolean gap;

    private Thread owner;
    private boolean started;
    private long mark;
    private long tickStart;
    private long satchelNanos;
    private long gameNanos;
    private long betweenNanos;
    private long idleNanos;
    private long idleStart = -1;
    private int holdDepth;
    private long holdStart;

    private long tickCount;
    private long lastGc;
    private boolean wroteSlowLine;
    private int ticksSinceSlowLine;
    private int skippedSlowTicks;
    private TickNumbers lastTick;

    /** A monitor on the real clock that writes its lines to {@code log}. */
    public static Monitor create(Consumer<String> log) {
        return new Monitor(System::nanoTime, Monitor::gcPauseNanos, log);
    }

    /** A monitor that is never told a tick began, so it records nothing. For code that is built without a side. */
    public static Monitor unwatched() {
        return new Monitor(System::nanoTime, () -> 0, line -> {});
    }

    /** How long the Java runtime has paused the program for memory cleanup so far, in nanoseconds. */
    private static long gcPauseNanos() {
        long millis = 0;
        for (java.lang.management.GarbageCollectorMXBean bean : java.lang.management.ManagementFactory
                .getGarbageCollectorMXBeans()) {
            millis += Math.max(0, bean.getCollectionTime());
        }
        return millis * 1_000_000L;
    }

    /** The name an item takes from a class: its name without the package, with a nested class's dot kept. */
    public static String nameOf(Class<?> type) {
        String name = type.getName();
        return name.substring(name.lastIndexOf('.') + 1).replace('$', '.');
    }

    /**
     * A monitor with nothing recorded yet.
     *
     * @param clock   nanoseconds, from a clock that only goes forward
     * @param gcNanos how long the Java runtime has paused the program so far, in nanoseconds
     * @param log     where the slow tick and minute lines go, one call for each line
     */
    public Monitor(LongSupplier clock, LongSupplier gcNanos, Consumer<String> log) {
        this.clock = clock;
        this.gcNanos = gcNanos;
        this.log = log;
    }

    // ---------------------------------------------------------------
    // Items
    // ---------------------------------------------------------------

    /**
     * The item named {@code name}, made the first time and kept after. Past {@link MonitorRules#MAX_ITEMS} names of a
     * kind, a new name gets the shared item {@link MonitorRules#OTHER}. A game section is not found here: the monitor
     * makes those as the game opens them.
     */
    public MonitorItem item(MonitorItem.Kind kind, String name) {
        Map<String, MonitorItem> byName = switch (kind) {
            case SATCHEL -> satchelItems;
            case MEASURE -> measureItems;
            case GAME -> throw new IllegalArgumentException("A game section is not named by a caller");
        };
        MonitorItem item = byName.get(name);
        if (item != null) return item;
        if (byName.size() >= MonitorRules.MAX_ITEMS) {
            if (kind == MonitorItem.Kind.SATCHEL) {
                if (otherSatchel == null) otherSatchel = register(new MonitorItem(kind, MonitorRules.OTHER));
                return otherSatchel;
            }
            if (otherMeasure == null) otherMeasure = register(new MonitorItem(kind, MonitorRules.OTHER));
            return otherMeasure;
        }
        item = register(new MonitorItem(kind, name));
        byName.put(name, item);
        return item;
    }

    private MonitorItem register(MonitorItem item) {
        all.add(item);
        return item;
    }

    /** Starts {@code item}: from now, what is not inside something else open is charged to it. */
    public void open(MonitorItem item) {
        if (!isOwnThread()) return;
        charge(clock.getAsLong());
        push(item);
    }

    /**
     * Ends {@code item}, and anything left open inside it.
     *
     * @throws IllegalStateException if it is not open: a programming error in Satchel
     */
    public void close(MonitorItem item) {
        if (!isOwnThread()) return;
        int at = depth - 1;
        while (at >= 0 && stack[at] != item) at--;
        if (at < 0) throw new IllegalStateException("Monitor item closed but not open: " + item.name());
        charge(clock.getAsLong());
        while (depth > at) closeTop();
    }

    /** Adds {@code n} to what the innermost item or section open has counted. Counts outside any are dropped. */
    public void count(MonitorItem.Count kind, long n) {
        if (!isOwnThread() || depth == 0) return;
        MonitorItem top = stack[depth - 1];
        top.tick.counts[kind.ordinal()] += n;
        touch(top);
    }

    /** Adds {@code n} to what a module counted on {@code item} this tick, whether or not it is open. */
    public void countOn(MonitorItem item, long n) {
        if (!isOwnThread()) return;
        item.tick.counts[MonitorItem.Count.COUNTED.ordinal()] += n;
        touch(item);
    }

    /** Whether the calling thread is the one the monitor watches. */
    public boolean isOwnThread() {
        return started && Thread.currentThread() == owner;
    }

    // ---------------------------------------------------------------
    // The game's sections
    // ---------------------------------------------------------------

    /** The game opened a section. Inside an item it stays with the item. */
    public void pushSection(String name) {
        pushSection(() -> name);
    }

    /** As {@link #pushSection(String)}, where the name is built only if a section is opened. */
    public void pushSection(Supplier<String> nameOf) {
        if (!isOwnThread()) return;
        if (satchelOpen > 0) {
            ignored[depth - 1]++;
            return;
        }
        String name = nameOf.get();
        charge(clock.getAsLong());
        MonitorItem parent = depth == 0 ? root : stack[depth - 1];
        MonitorItem section = parent.section(name);
        if (section == null) {
            if (all.size() >= 2 * MonitorRules.MAX_ITEMS) {
                if (otherSection == null) otherSection = register(new MonitorItem(MonitorItem.Kind.GAME, MonitorRules.OTHER));
                section = otherSection;
            } else {
                section = register(parent.addSection(name));
            }
        }
        if (depth == 0 && name.equals(MonitorRules.GAP_SECTION)) gap = true;
        push(section);
    }

    /** The game closed the section it opened last. */
    public void popSection() {
        if (!isOwnThread() || depth == 0) return;
        if (satchelOpen > 0) {
            if (ignored[depth - 1] > 0) ignored[depth - 1]--;
            return;
        }
        charge(clock.getAsLong());
        closeTop();
    }

    /** The game closed its last section and opened {@code name} at the same level. */
    public void popPushSection(String name) {
        popSection();
        pushSection(name);
    }

    /** As {@link #popPushSection(String)}, where the name is built only if a section is opened. */
    public void popPushSection(Supplier<String> name) {
        popSection();
        pushSection(name);
    }

    // ---------------------------------------------------------------
    // Waiting and sleeping
    // ---------------------------------------------------------------

    /** The server thread was held until something is ready. Held after a tick has ended is just waiting for the next. */
    public void holdBegin() {
        if (!isOwnThread() || gap) return;
        if (holdDepth++ == 0) holdStart = clock.getAsLong();
    }

    /** The hold ended. One of {@link MonitorRules#WAIT_MIN_NANOS} or more is a wait on the innermost item. */
    public void holdEnd() {
        if (!isOwnThread() || holdDepth == 0 || --holdDepth > 0) return;
        long held = clock.getAsLong() - holdStart;
        if (held < MonitorRules.WAIT_MIN_NANOS || depth == 0) return;
        MonitorItem top = stack[depth - 1];
        top.tick.waits++;
        top.tick.waitNanos += held;
        touch(top);
    }

    /** The thread has nothing to run. After a tick that is idle time; inside one it is part of a wait. */
    public void idleBegin() {
        if (!isOwnThread() || !gap || idleStart >= 0) return;
        idleStart = clock.getAsLong();
    }

    /** The thread has work again. */
    public void idleEnd() {
        if (!isOwnThread() || idleStart < 0) return;
        takeIdle(clock.getAsLong());
    }

    /** Counts the sleep that began at {@code idleStart} as idle time, and not as the time of the item it slept in. */
    private void takeIdle(long now) {
        long slept = now - idleStart;
        idleNanos += slept;
        if (depth > 0) own[depth - 1] -= slept;
        idleStart = -1;
    }

    // ---------------------------------------------------------------
    // Ticks
    // ---------------------------------------------------------------

    /**
     * A server tick started, which ends the one before. The calling thread becomes the one the monitor watches.
     *
     * @param budgetNanos the line's length for a tick
     * @param behindNanos how late this tick started
     * @param sprinting   whether the server runs ticks back to back, so that no tick is slow and none is behind
     */
    public void tickStarted(long budgetNanos, long behindNanos, boolean sprinting) {
        long now = clock.getAsLong();
        if (started) {
            if (Thread.currentThread() != owner) return;
            charge(now);
            if (idleStart >= 0) takeIdle(now);
            while (depth > 0) closeTop();
            finishTick(now, budgetNanos, sprinting ? 0 : Math.max(0, behindNanos), sprinting);
        } else {
            started = true;
            owner = Thread.currentThread();
            lastGc = gcNanos.getAsLong();
        }
        mark = now;
        tickStart = now;
        satchelNanos = 0;
        gameNanos = 0;
        betweenNanos = 0;
        idleNanos = 0;
        gap = false;
        holdDepth = 0;
    }

    /**
     * The thread it watches has stopped, as a server's does when the server stops. A single-player game opens each world
     * on a new server thread and keeps the one foundation, so without this the monitor would go on waiting for the old
     * thread. The tick that was running is dropped with what was open in it, and the next {@link #tickStarted}, on
     * whichever thread calls it, starts again. The window keeps what it holds, so a report still covers the last minute.
     * Does nothing on any thread but the one it watches.
     */
    public void stopped() {
        if (!isOwnThread()) return;
        while (depth > 0) stack[--depth] = null;
        satchelOpen = 0;
        sectionsOpen = 0;
        for (MonitorItem item : touched) {
            item.tick.clear();
            item.touched = false;
        }
        touched.clear();
        gap = false;
        idleStart = -1;
        holdDepth = 0;
        started = false;
        owner = null;
    }

    private void finishTick(long now, long budget, long behind, boolean sprinting) {
        long total = now - tickStart;
        long idle = Math.min(idleNanos, total);
        long between = Math.max(0, betweenNanos - idle);
        TickNumbers numbers = new TickNumbers(++tickCount, satchelNanos, gameNanos, between, idle, total - idle, behind,
                budget, sprinting);
        ticksSinceSlowLine++;

        boolean slowest = window.isSlowestOfPart(numbers.busy());
        List<ItemTotal> top = numbers.slow() || slowest ? topOfTick() : null;
        long gc = gcNanos.getAsLong();
        window.record(numbers, gc - lastGc, slowest ? top : null, touched);
        lastGc = gc;
        for (MonitorItem item : touched) {
            item.tick.clear();
            item.touched = false;
        }
        touched.clear();
        lastTick = numbers;

        if (numbers.slow()) {
            if (!wroteSlowLine || ticksSinceSlowLine >= MonitorRules.SLOW_LINE_EVERY_TICKS) {
                log.accept(MonitorReport.slowTick(numbers, top, skippedSlowTicks, gaugeText()));
                wroteSlowLine = true;
                ticksSinceSlowLine = 0;
                skippedSlowTicks = 0;
            } else {
                skippedSlowTicks++;
            }
        }
        if (tickCount % MonitorRules.MINUTE_TICKS == 0) {
            log.accept(MonitorReport.minute(window.summary(), window.topItems(MonitorRules.LINE_ITEMS), gaugeText()));
        }
    }

    /** The tick's most expensive items, before its tallies are cleared. */
    private List<ItemTotal> topOfTick() {
        List<ItemTotal> totals = new ArrayList<>();
        for (MonitorItem item : touched) totals.add(ItemTotal.of(item, item.tick));
        totals.sort(Comparator.comparingLong(ItemTotal::nanos).reversed());
        return totals.size() > MonitorRules.LINE_ITEMS
                ? new ArrayList<>(totals.subList(0, MonitorRules.LINE_ITEMS)) : totals;
    }

    // ---------------------------------------------------------------
    // Reporting
    // ---------------------------------------------------------------

    /**
     * Something worth showing beside a tick's numbers, such as the chunks on order. Asked only when a line is written.
     *
     * @param name written after the number: "chunks on order"
     */
    public void gauge(String name, LongSupplier value) {
        gauges.add(new Gauge(name, value));
    }

    private String gaugeText() {
        StringBuilder out = new StringBuilder();
        for (Gauge gauge : gauges) {
            long value = gauge.value().getAsLong();
            if (value == 0) continue;
            if (out.length() > 0) out.append(", ");
            out.append(value).append(' ').append(gauge.name());
        }
        return out.toString();
    }

    /** The last tick's numbers, or null before the first has ended. */
    public TickNumbers lastTick() {
        return lastTick;
    }

    /** The numbers kept for the recent ticks. */
    public MonitorWindow window() {
        return window;
    }

    /** The lines for {@code /satchel monitor}, or for {@code /satchel monitor all} with {@code every}. */
    public List<String> report(boolean every) {
        if (every) return MonitorReport.all(window.topItems(Integer.MAX_VALUE));
        return MonitorReport.command(window.summary(), window.topItems(MonitorRules.COMMAND_ITEMS), window.slowest());
    }

    // ---------------------------------------------------------------
    // The stack
    // ---------------------------------------------------------------

    /** Charges the time since the last event to what is innermost, and to the tick's number for it. */
    private void charge(long now) {
        long elapsed = now - mark;
        mark = now;
        if (elapsed <= 0) return;
        MonitorItem top = depth == 0 ? root : stack[depth - 1];
        if (depth > 0) own[depth - 1] += elapsed;
        if (top.kind() != MonitorItem.Kind.GAME) satchelNanos += elapsed;
        else if (gap) betweenNanos += elapsed;
        else gameNanos += elapsed;
    }

    private void push(MonitorItem item) {
        if (depth == stack.length) {
            stack = java.util.Arrays.copyOf(stack, depth * 2);
            own = java.util.Arrays.copyOf(own, depth * 2);
            ignored = java.util.Arrays.copyOf(ignored, depth * 2);
        }
        stack[depth] = item;
        own[depth] = 0;
        ignored[depth] = 0;
        depth++;
        if (item.kind() == MonitorItem.Kind.GAME) sectionsOpen++;
        else satchelOpen++;
        touch(item);
    }

    private void closeTop() {
        int at = --depth;
        MonitorItem item = stack[at];
        stack[at] = null;
        item.tick.addRun(own[at]);
        if (item.kind() == MonitorItem.Kind.GAME) {
            if (--sectionsOpen == 0) gap = false;
        } else {
            satchelOpen--;
        }
    }

    private void touch(MonitorItem item) {
        if (item.touched) return;
        item.touched = true;
        touched.add(item);
    }
}
