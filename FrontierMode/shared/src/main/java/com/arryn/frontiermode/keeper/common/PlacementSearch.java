package com.arryn.frontiermode.keeper.common;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * The bookkeeping of a Keeper's pad search (wiki/frontiermode/architecture/keeper.md § Placement): how many candidates
 * have been read, the best safe one with its score, and the best one of any kind with its score. A search reads one
 * candidate a tick, so this is what carries it from tick to tick. It is in memory only, kept on the Keeper's fixture
 * for a record with no position and dropped when the position commits. A restart starts the search again.
 *
 * <p>Plain logic with no Minecraft type, so that twenty offers can be tested to give the winner the old single loop did.
 *
 * @param <T> what a candidate's ground is: a {@code BlockPos} in the game
 */
public final class PlacementSearch<T> {

    private int read;
    private final Set<Object> keys = new HashSet<>();
    private T bestSafe;
    private double bestSafeScore = Double.NEGATIVE_INFINITY;
    private T bestAny;
    private double bestAnyScore = Double.NEGATIVE_INFINITY;

    /**
     * Takes one candidate read and scored. The best of any kind is the highest score; the best safe one is the highest
     * score among those not disqualified. The first of equal scores wins.
     *
     * @param safe whether the candidate is not disqualified by a hazard
     */
    public void offer(T ground, double score, boolean safe) {
        read++;
        if (score > bestAnyScore) {
            bestAnyScore = score;
            bestAny = ground;
        }
        if (safe && score > bestSafeScore) {
            bestSafeScore = score;
            bestSafe = ground;
        }
    }

    /**
     * Whether {@code key}, which names where a candidate is (its chunk), has not been seen before, and remembers it. The
     * search asks before it reads, so a chunk it already scored is not read twice.
     */
    public boolean isNew(Object key) {
        return keys.add(key);
    }

    /** How many candidates have been offered. */
    public int read() {
        return read;
    }

    /** The best candidate that was not disqualified, if there was one. */
    public Optional<T> bestSafe() {
        return Optional.ofNullable(bestSafe);
    }

    /**
     * The best candidate of any kind.
     *
     * @throws IllegalStateException if nothing was offered
     */
    public T bestAny() {
        if (bestAny == null) {
            throw new IllegalStateException("No candidate was offered");
        }
        return bestAny;
    }
}
