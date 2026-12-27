package com.arryn.satchel.common.land;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.world.level.ChunkPos;

/**
 * The chunks of one dimension known to be built, one bit each. A page covers 32 by 32 chunks and is made when its first
 * chunk is noted, so how far apart they are costs nothing.
 */
public final class LandNotes {

    private static final int PAGE_BITS = 5;
    private static final int PAGE_MASK = (1 << PAGE_BITS) - 1;
    private static final int PAGE_LONGS = (1 << 2 * PAGE_BITS) / Long.SIZE;

    private final Long2ObjectOpenHashMap<long[]> pages = new Long2ObjectOpenHashMap<>();

    /**
     * Whether {@code chunk} has been noted as built.
     *
     * @param chunk its position, packed as {@code ChunkPos.asLong} does
     */
    public boolean has(long chunk) {
        long[] page = pages.get(pageOf(chunk));
        return page != null && (page[bitOf(chunk) / Long.SIZE] & 1L << bitOf(chunk)) != 0;
    }

    /**
     * Notes {@code chunk} as built.
     *
     * @param chunk its position, packed as {@code ChunkPos.asLong} does
     */
    public void add(long chunk) {
        long key = pageOf(chunk);
        long[] page = pages.get(key);
        if (page == null) pages.put(key, page = new long[PAGE_LONGS]);
        page[bitOf(chunk) / Long.SIZE] |= 1L << bitOf(chunk);
    }

    private static long pageOf(long chunk) {
        return ChunkPos.asLong(ChunkPos.getX(chunk) >> PAGE_BITS, ChunkPos.getZ(chunk) >> PAGE_BITS);
    }

    private static int bitOf(long chunk) {
        return (ChunkPos.getX(chunk) & PAGE_MASK) << PAGE_BITS | ChunkPos.getZ(chunk) & PAGE_MASK;
    }
}
