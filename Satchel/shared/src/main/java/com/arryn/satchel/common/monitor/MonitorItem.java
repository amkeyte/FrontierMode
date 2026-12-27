package com.arryn.satchel.common.monitor;

import java.util.HashMap;
import java.util.Map;

/** One named line in the monitor's report, with its time and counts for this tick and for each part of the window. */
public final class MonitorItem {

    /** Whose work an item is. */
    public enum Kind {
        /** Work Satchel opens an item for: a Trinket, an event, a jig's upkeep. */
        SATCHEL,
        /** Work a module named through {@link Measure}. */
        MEASURE,
        /** A section the game named. */
        GAME
    }

    /** What the monitor counts instead of timing. */
    public enum Count {
        /** How often the game looked up a chunk. */
        CHUNK_LOOKUPS,
        /** How many of those lookups the game's small chunk cache could not answer. */
        LOOKUP_MISSES,
        /** How often the game searched an area for entities. */
        AREA_SEARCHES,
        /** What a module counted through {@link Measure#count}. */
        COUNTED
    }

    /** Time and counts over one stretch: a tick, or a part of the window. */
    static final class Tally {
        long nanos;
        long runs;
        long longest;
        long waits;
        long waitNanos;
        final long[] counts = new long[Count.values().length];

        void addRun(long ownNanos) {
            nanos += ownNanos;
            runs++;
            if (ownNanos > longest) longest = ownNanos;
        }

        void add(Tally other) {
            nanos += other.nanos;
            runs += other.runs;
            longest = Math.max(longest, other.longest);
            waits += other.waits;
            waitNanos += other.waitNanos;
            for (int i = 0; i < counts.length; i++) counts[i] += other.counts[i];
        }

        void clear() {
            nanos = 0;
            runs = 0;
            longest = 0;
            waits = 0;
            waitNanos = 0;
            java.util.Arrays.fill(counts, 0);
        }

        boolean isEmpty() {
            if (runs != 0 || waits != 0 || nanos != 0) return false;
            for (long count : counts) if (count != 0) return false;
            return true;
        }
    }

    private final Kind kind;
    private final String name;
    private Map<String, MonitorItem> sections;

    /** This tick's tally. */
    final Tally tick = new Tally();

    /** The window's parts, each null until something is folded into it. */
    final Tally[] parts = new Tally[MonitorRules.PARTS];

    boolean touched;

    MonitorItem(Kind kind, String name) {
        this.kind = kind;
        this.name = name;
    }

    /** Whose work it is. */
    public Kind kind() {
        return kind;
    }

    /** What the report calls it. */
    public String name() {
        return name;
    }

    /** The section of the game opened directly inside this one, or null if none has been. */
    MonitorItem section(String sectionName) {
        return sections == null ? null : sections.get(sectionName);
    }

    /** Remembers the section {@code sectionName} opened inside this one, named by its whole path. */
    MonitorItem addSection(String sectionName) {
        if (sections == null) sections = new HashMap<>();
        String path = name.isEmpty() ? sectionName : name + " > " + sectionName;
        MonitorItem child = new MonitorItem(Kind.GAME, path);
        sections.put(sectionName, child);
        return child;
    }
}
