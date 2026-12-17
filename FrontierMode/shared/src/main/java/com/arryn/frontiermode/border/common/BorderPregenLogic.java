package com.arryn.frontiermode.border.common;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Which chunks a Border's disk needs, and in what order Border hands them to Satchel's Land Builder (Border
 * Pregeneration, Which chunks, and in what order). Pure logic with no Minecraft type, split out for the same
 * unit-testability reason {@link BorderMathLogic} is; the fixture turns each pair into a {@code ChunkPos} at the edge.
 */
public final class BorderPregenLogic {

    /** Chunks along one side of a group. Building a chunk half-builds its surroundings, so a group is built together. */
    private static final int GROUP = 4;

    private BorderPregenLogic() {}

    /**
     * Every chunk that touches the closed disk of {@code radius} blocks around the middle of the block at
     * {@code centerBlockX, centerBlockZ}, as {@code {chunkX, chunkZ}} pairs. A chunk is listed when any block of it has
     * its middle within the radius of the center block's middle, which is {@code BorderMath}'s own "inside", so every
     * block a Border calls inside lies on a listed chunk wherever in its chunk the center sits.
     *
     * <p>
     * The order is the middle first, neighbors together: the chunks fall into groups of 4 by 4 chunks, the middle group
     * holding the center chunk. Groups go ring by ring outward, walking round each ring from a corner, and the rows
     * inside a group are walked back and forth. The order is the same every time for the same arguments.
     *
     * @throws IllegalArgumentException if {@code radius} is negative
     */
    public static List<int[]> chunksFor(int centerBlockX, int centerBlockZ, int radius) {
        if (radius < 0) {
            throw new IllegalArgumentException("radius must not be negative: " + radius);
        }

        int centerChunkX = centerBlockX >> 4;
        int centerChunkZ = centerBlockZ >> 4;
        int reach = (radius >> 4) + 1;
        double x = centerBlockX + 0.5;
        double z = centerBlockZ + 0.5;
        double radiusSquared = (double) radius * radius;

        List<int[]> chunks = new ArrayList<>();
        for (int chunkX = centerChunkX - reach; chunkX <= centerChunkX + reach; chunkX++) {
            for (int chunkZ = centerChunkZ - reach; chunkZ <= centerChunkZ + reach; chunkZ++) {
                // The nearest block middle of the chunk to the center: the center's own middle if it lies over the
                // chunk, else the middle of the block at the chunk's near edge.
                double dx = x - Math.max(chunkX * 16.0 + 0.5, Math.min(x, chunkX * 16.0 + 15.5));
                double dz = z - Math.max(chunkZ * 16.0 + 0.5, Math.min(z, chunkZ * 16.0 + 15.5));
                if (dx * dx + dz * dz <= radiusSquared) {
                    chunks.add(new int[] {chunkX, chunkZ});
                }
            }
        }

        chunks.sort(Comparator
                .comparingInt((int[] c) -> ring(group(c[0], centerChunkX), group(c[1], centerChunkZ)))
                .thenComparingInt(c -> stepsRound(group(c[0], centerChunkX), group(c[1], centerChunkZ)))
                .thenComparingInt(c -> c[1])
                .thenComparingInt(c -> (c[1] & 1) == 0 ? c[0] : -c[0]));
        return chunks;
    }

    /** Which group a chunk coordinate is in along one axis, the middle group being 0. */
    private static int group(int chunk, int center) {
        return Math.floorDiv(chunk - center + GROUP / 2, GROUP);
    }

    private static int ring(int groupX, int groupZ) {
        return Math.max(Math.abs(groupX), Math.abs(groupZ));
    }

    /** How far round its ring a group is, walking from one corner along each side in turn. */
    private static int stepsRound(int groupX, int groupZ) {
        int ring = ring(groupX, groupZ);
        int side = 2 * ring;
        if (ring == 0) return 0;
        if (groupZ == -ring && groupX < ring) return groupX + ring;
        if (groupX == ring && groupZ < ring) return side + groupZ + ring;
        if (groupZ == ring && groupX > -ring) return 2 * side + ring - groupX;
        return 3 * side + ring - groupZ;
    }
}
