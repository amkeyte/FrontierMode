package com.arryn.satchel.common.monitor;

/** What one item did over a stretch of time, as plain values a report can print. */
public record ItemTotal(String name, MonitorItem.Kind kind, long nanos, long runs, long longest, long chunkLookups,
                        long lookupMisses, long areaSearches, long counted, long waits, long waitNanos) {

    static ItemTotal of(MonitorItem item, MonitorItem.Tally tally) {
        long[] counts = tally.counts;
        return new ItemTotal(item.name(), item.kind(), tally.nanos, tally.runs, tally.longest,
                counts[MonitorItem.Count.CHUNK_LOOKUPS.ordinal()], counts[MonitorItem.Count.LOOKUP_MISSES.ordinal()],
                counts[MonitorItem.Count.AREA_SEARCHES.ordinal()], counts[MonitorItem.Count.COUNTED.ordinal()],
                tally.waits, tally.waitNanos);
    }
}
