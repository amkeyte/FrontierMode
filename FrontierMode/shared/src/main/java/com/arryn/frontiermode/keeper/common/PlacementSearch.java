package com.arryn.frontiermode.keeper.common;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * The bookkeeping of a Keeper's search for a place (wiki/frontiermode/architecture/keeper/creation.md § Placement): how
 * many spots have been read and in which round, the chunks they were in, and the best safe one and the best one of any
 * kind, each with its score. A search reads one spot at a time over many ticks, and this is what carries it from one to
 * the next. It is in memory only, kept on the Keeper's fixture for a record with no position and dropped when the position
 * commits. A restart starts the search again.
 *
 * <p>Plain logic with no Minecraft type, so that a whole search can be tested without a game.
 *
 * @param <T> what a spot's ground is: a {@code BlockPos} in the game
 */
public final class PlacementSearch<T> {

    private final int spotsPerRound;
    private final int maxRounds;

    private int read;
    private final Set<Long> scored = new HashSet<>();
    private T bestSafe;
    private double bestSafeScore = Double.NEGATIVE_INFINITY;
    private T bestAny;
    private double bestAnyScore = Double.NEGATIVE_INFINITY;

    /** A search of up to {@code maxRounds} rounds, each of {@code spotsPerRound} spots. */
    public PlacementSearch(int spotsPerRound, int maxRounds) {
        this.spotsPerRound = spotsPerRound;
        this.maxRounds = maxRounds;
    }

    /**
     * Takes one spot read and scored. The best of any kind is the highest score; the best safe one is the highest score
     * among those not disqualified. The first of equal scores wins.
     *
     * @param chunk the chunk the spot is in, which counts as scored from now on
     * @param safe  whether the spot is not disqualified by a hazard
     */
    public void offer(long chunk, T ground, double score, boolean safe) {
        read++;
        scored.add(chunk);
        if (score > bestAnyScore) {
            bestAnyScore = score;
            bestAny = ground;
        }
        if (safe && score > bestSafeScore) {
            bestSafeScore = score;
            bestSafe = ground;
        }
    }

    /** Whether a spot in {@code chunk} has been read, in this round or an earlier one. */
    public boolean hasScored(long chunk) {
        return scored.contains(chunk);
    }

    /** How many spots have been read, in every round together. */
    public int read() {
        return read;
    }

    /** The round of the last spot read, counted from 1, and 0 before there is one. */
    public int round() {
        return (read + spotsPerRound - 1) / spotsPerRound;
    }

    /**
     * Whether the search is over. It ends with the first round that has a safe spot in it, and with the last round
     * whatever that one found, so {@link #bestSafe} is the best of the round it ended with.
     */
    public boolean isOver() {
        boolean roundEnded = read > 0 && read % spotsPerRound == 0;
        return roundEnded && (bestSafe != null || round() >= maxRounds);
    }

    /** The best spot that was not disqualified, if there was one. */
    public Optional<T> bestSafe() {
        return Optional.ofNullable(bestSafe);
    }

    /**
     * The best spot of any kind, of all the rounds.
     *
     * @throws IllegalStateException if nothing was offered
     */
    public T bestAny() {
        if (bestAny == null) {
            throw new IllegalStateException("No spot was offered");
        }
        return bestAny;
    }
}
