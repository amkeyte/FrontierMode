package com.arryn.satchel.common.monitor;

import java.util.ArrayList;
import java.util.List;

/** The monitor's lines, made from plain values. */
public final class MonitorReport {

    private MonitorReport() {}

    /**
     * The line for a slow tick.
     *
     * @param skipped how many slow ticks since the last line had none
     * @param gauges  what else was going on, or empty
     */
    public static String slowTick(TickNumbers n, List<ItemTotal> top, int skipped, String gauges) {
        StringBuilder out = new StringBuilder("[Monitor] slowTick(): busy ").append(ms(n.busy())).append(" ms, behind ")
                .append(ms(n.behind())).append(" | between ticks ").append(ms(n.between())).append(", game ")
                .append(ms(n.game())).append(", Satchel ").append(ms(n.satchel()));
        if (!gauges.isEmpty()) out.append(" | ").append(gauges);
        if (skipped > 0) out.append(" | ").append(skipped).append(skipped == 1 ? " slow tick" : " slow ticks")
                .append(" since the last line had none");
        for (ItemTotal item : top) out.append("\n  ").append(item(item));
        return out.toString();
    }

    /** The line for a minute: each number's typical and worst, and the most expensive items. */
    public static String minute(MonitorWindow.Summary s, List<ItemTotal> top, String gauges) {
        StringBuilder out = new StringBuilder("[Monitor] minute(): ").append(s.ticks()).append(" ticks, ")
                .append(s.slowTicks()).append(" slow, memory cleanup ").append(ms(s.gcNanos())).append(" ms");
        if (!gauges.isEmpty()) out.append(" | ").append(gauges);
        out.append("\n  ").append(numbers(s));
        for (ItemTotal item : top) out.append("\n  ").append(item(item));
        return out.toString();
    }

    /** The lines for {@code /satchel monitor}. */
    public static List<String> command(MonitorWindow.Summary s, List<ItemTotal> top, MonitorWindow.SlowTick slowest) {
        List<String> lines = new ArrayList<>();
        lines.add("Last " + s.ticks() + " ticks, " + s.slowTicks() + " slow, memory cleanup " + ms(s.gcNanos()) + " ms");
        lines.add(numbers(s));
        if (!top.isEmpty()) lines.add("Most expensive:");
        for (ItemTotal item : top) lines.add("  " + item(item));
        if (slowest != null) {
            TickNumbers n = slowest.numbers();
            lines.add("Busiest tick: busy " + ms(n.busy()) + " ms, behind " + ms(n.behind()) + " | between ticks "
                    + ms(n.between()) + ", game " + ms(n.game()) + ", Satchel " + ms(n.satchel()));
            for (ItemTotal item : slowest.items()) lines.add("  " + item(item));
        }
        return lines;
    }

    /** The lines for {@code /satchel monitor all}: every item. */
    public static List<String> all(List<ItemTotal> every) {
        List<String> lines = new ArrayList<>();
        lines.add("[Monitor] all(): " + every.size() + " items, the most expensive first");
        for (ItemTotal item : every) lines.add("  " + item(item));
        return lines;
    }

    private static String numbers(MonitorWindow.Summary s) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < TickNumbers.NAMES.length; i++) {
            if (i > 0) out.append(", ");
            out.append(TickNumbers.NAMES[i]).append(' ').append(ms(s.typical()[i])).append(" ms (worst ")
                    .append(ms(s.worst()[i])).append(')');
        }
        return out.toString();
    }

    /** One item: its name, time and runs, then whatever it counted or waited for. */
    static String item(ItemTotal t) {
        StringBuilder out = new StringBuilder(t.name()).append(' ').append(ms(t.nanos())).append(" ms, ")
                .append(t.runs()).append(t.runs() == 1 ? " run" : " runs");
        if (t.chunkLookups() > 0) out.append(", ").append(t.chunkLookups()).append(" chunk lookups");
        if (t.lookupMisses() > 0) out.append(", ").append(t.lookupMisses()).append(" lookup misses");
        if (t.areaSearches() > 0) out.append(", ").append(t.areaSearches()).append(" area searches");
        if (t.counted() > 0) out.append(", counted ").append(t.counted());
        if (t.waits() > 0) {
            out.append(", waited ").append(ms(t.waitNanos())).append(" ms");
            out.append(t.waits() == 1 ? " once" : " " + t.waits() + " times");
        }
        return out.toString();
    }

    /** Milliseconds as a short number: whole from 10, else to a tenth, with no ".0". */
    static String ms(long nanos) {
        if (nanos >= 10_000_000L) return Long.toString(Math.round(nanos / 1_000_000.0));
        long tenths = Math.round(nanos / 100_000.0);
        return tenths % 10 == 0 ? Long.toString(tenths / 10) : (tenths / 10) + "." + (tenths % 10);
    }
}
