package com.arryn.satchel.common.land;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;

/** One dimension's land: what is known to be built, what is on order, and the reads of its save file. */
final class LandDimension {

    final LandGround ground;
    final LandNotes notes = new LandNotes();
    final LandReads reads;

    /** Each chunk on order, and the ticks it has been out that count against it. */
    final Long2IntOpenHashMap orders = new Long2IntOpenHashMap();

    LandDimension(LandGround ground) {
        this.ground = ground;
        this.reads = new LandReads(ground);
    }

    /** Whether the chunk is built, as far as can be told at once. */
    boolean isKnown(long chunk) {
        return notes.has(chunk) || ground.isLoaded(chunk);
    }

    void order(long chunk) {
        ground.order(chunk);
        orders.put(chunk, 0);
    }

    void releaseAll() {
        for (LongIterator chunks = orders.keySet().iterator(); chunks.hasNext(); ) ground.release(chunks.nextLong());
        orders.clear();
    }
}
