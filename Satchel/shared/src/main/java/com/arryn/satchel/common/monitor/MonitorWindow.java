package com.arryn.satchel.common.monitor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The last {@link MonitorRules#MINUTE_TICKS} ticks, kept in {@link MonitorRules#PARTS} parts of
 * {@link MonitorRules#PART_TICKS} ticks, with the slowest tick of each part. A tick that finds the newest part full
 * drops the oldest part and starts a new one.
 */
public final class MonitorWindow {

    /** A tick, with the items that took its time. */
    public record SlowTick(TickNumbers numbers, List<ItemTotal> items) {}

    /**
     * Each number's typical value (its mean) and worst over the window, in the order of {@link TickNumbers#NAMES}.
     *
     * @param gcNanos how long the Java runtime paused the program for memory cleanup
     */
    public record Summary(int ticks, int slowTicks, long gcNanos, long[] typical, long[] worst) {}

    private static final class Part {
        int ticks;
        int slow;
        long gcNanos;
        final long[] sum = new long[TickNumbers.NAMES.length];
        final long[] worst = new long[TickNumbers.NAMES.length];
        SlowTick slowest;
    }

    private final List<MonitorItem> items;
    private final Part[] parts = new Part[MonitorRules.PARTS];
    private int current;

    /** @param items every item the monitor has, shared so the window can clear a part from all of them */
    MonitorWindow(List<MonitorItem> items) {
        this.items = items;
        parts[0] = new Part();
    }

    /** Whether a tick this busy is the slowest the current part has seen, so its items are worth keeping. */
    boolean isSlowestOfPart(long busy) {
        Part part = parts[current];
        return part.ticks == MonitorRules.PART_TICKS || part.slowest == null || busy > part.slowest.numbers().busy();
    }

    /**
     * Adds one tick.
     *
     * @param slowestItems the tick's items if it is the slowest of the part, else null
     * @param touched      the items that did anything in the tick
     */
    void record(TickNumbers numbers, long gcNanos, List<ItemTotal> slowestItems, List<MonitorItem> touched) {
        if (parts[current].ticks == MonitorRules.PART_TICKS) {
            current = (current + 1) % MonitorRules.PARTS;
            parts[current] = new Part();
            for (MonitorItem item : items) item.parts[current] = null;
        }
        Part part = parts[current];
        part.ticks++;
        if (numbers.slow()) part.slow++;
        part.gcNanos += gcNanos;
        long[] values = numbers.values();
        for (int i = 0; i < values.length; i++) {
            part.sum[i] += values[i];
            part.worst[i] = Math.max(part.worst[i], values[i]);
        }
        if (slowestItems != null) part.slowest = new SlowTick(numbers, slowestItems);

        for (MonitorItem item : touched) {
            MonitorItem.Tally tally = item.parts[current];
            if (tally == null) item.parts[current] = tally = new MonitorItem.Tally();
            tally.add(item.tick);
        }
    }

    /** The numbers over the whole window. */
    public Summary summary() {
        int ticks = 0;
        int slow = 0;
        long gc = 0;
        long[] sum = new long[TickNumbers.NAMES.length];
        long[] worst = new long[TickNumbers.NAMES.length];
        for (Part part : parts) {
            if (part == null) continue;
            ticks += part.ticks;
            slow += part.slow;
            gc += part.gcNanos;
            for (int i = 0; i < sum.length; i++) {
                sum[i] += part.sum[i];
                worst[i] = Math.max(worst[i], part.worst[i]);
            }
        }
        long[] typical = new long[sum.length];
        if (ticks > 0) for (int i = 0; i < sum.length; i++) typical[i] = sum[i] / ticks;
        return new Summary(ticks, slow, gc, typical, worst);
    }

    /** The items that did anything in the window, the most expensive first, at most {@code limit}. */
    public List<ItemTotal> topItems(int limit) {
        List<ItemTotal> totals = new ArrayList<>();
        for (MonitorItem item : items) {
            MonitorItem.Tally all = new MonitorItem.Tally();
            for (MonitorItem.Tally part : item.parts) if (part != null) all.add(part);
            if (!all.isEmpty()) totals.add(ItemTotal.of(item, all));
        }
        totals.sort(Comparator.comparingLong(ItemTotal::nanos).reversed());
        return totals.size() > limit ? new ArrayList<>(totals.subList(0, limit)) : totals;
    }

    /** The busiest tick of the window, or null before the first. */
    public SlowTick slowest() {
        SlowTick best = null;
        for (Part part : parts) {
            if (part == null || part.slowest == null) continue;
            if (best == null || part.slowest.numbers().busy() > best.numbers().busy()) best = part.slowest;
        }
        return best;
    }
}
