package com.arryn.satchel.common.monitor;

import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.guts.LogicalFoundation;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Gives one part of a module's work a line of its own in the {@link Monitor}'s report. Optional: without it the same
 * time is in the Trinket or event that ran the work.
 *
 * <p>
 * It goes around a loop, never inside one. The work runs the same with the monitor off, on a thread the monitor does
 * not watch, and in a unit test; an exception passes through unchanged. A {@code Measure} used on the client counts on
 * the client's monitor.
 *
 * <pre>{@code
 * private static final Measure SITE_SEARCH = Measure.named("example:site search");
 *
 * Site best = SITE_SEARCH.get(() -> findSite(level));
 * SITE_SEARCH.count(tried);
 * }</pre>
 */
public final class Measure {

    private record Bound(Monitor monitor, MonitorItem item) {}

    private final String name;
    private volatile Bound bound;

    private Measure(String name) {
        this.name = name;
    }

    /**
     * A {@code Measure} whose time is reported under {@code name}.
     *
     * @param name starts with the module's id and a colon, as in {@code example:site search}, so that two modules
     *             cannot pick the same name. Kept as a constant.
     * @throws IllegalArgumentException if there is no module id before a colon
     */
    public static Measure named(String name) {
        Objects.requireNonNull(name, "name");
        int colon = name.indexOf(':');
        if (colon <= 0 || colon == name.length() - 1) {
            throw new IllegalArgumentException(
                    "A Measure name starts with its module's id and a colon, as in \"example:site search\": " + name);
        }
        return new Measure(name);
    }

    /** Runs {@code work} as an item of this name. */
    public void run(Runnable work) {
        Objects.requireNonNull(work, "work");
        Bound mine = bind();
        if (mine == null) {
            work.run();
            return;
        }
        mine.monitor.open(mine.item);
        try {
            work.run();
        } finally {
            mine.monitor.close(mine.item);
        }
    }

    /** Runs {@code work} as an item of this name and returns its answer. */
    public <T> T get(Supplier<T> work) {
        Objects.requireNonNull(work, "work");
        Bound mine = bind();
        if (mine == null) return work.get();
        mine.monitor.open(mine.item);
        try {
            return work.get();
        } finally {
            mine.monitor.close(mine.item);
        }
    }

    /**
     * Adds {@code n} to the number on this name's line for the tick: sites tried, mobs looked at. It may be called
     * after the run, as in the example above, and does nothing where the monitor is not watching.
     */
    public void count(long n) {
        Bound mine = bind();
        if (mine != null) mine.monitor.countOn(mine.item, n);
    }

    /** This side's monitor and this name's item in it, or null where the monitor is off or not watching this thread. */
    @SuppressWarnings("deprecation")
    private Bound bind() {
        LogicalFoundation foundation = Satchel.peekFoundation();
        if (foundation == null) return null;
        Monitor monitor = foundation.monitor();
        if (!monitor.isOwnThread()) return null;
        Bound current = bound;
        if (current == null || current.monitor != monitor) {
            current = new Bound(monitor, monitor.item(MonitorItem.Kind.MEASURE, name));
            bound = current;
        }
        return current;
    }
}
