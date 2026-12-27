package com.arryn.frontiermode.core;

/**
 * Keeps single chunks loaded until its owner lets them go. One for each owner: two may hold the same chunk, and each
 * lets go only of its own. An interface, so that rules built on it can be tried without a game; the game's is
 * {@code ServerLandHold}. Chunks are named by {@code ChunkPos.toLong}.
 *
 * <p>Nothing is saved: a hold ends with the level. Until then a missed {@link #letGo} keeps its chunk loaded, and nothing
 * says so.
 */
// see wiki frontiermode/architecture/core § Land holds
public interface LandHold {

    /** Whether {@code chunk} is there to be read now. It never waits for one that is not. */
    boolean isLoaded(long chunk);

    /**
     * Whether {@code chunk} is loaded and so are the mobs saved with it, which come after it. Only then does a mob that
     * is not in the level mean one that is not in the chunk.
     */
    boolean mobsLoaded(long chunk);

    /**
     * Keeps {@code chunk} loaded, with nothing in it ticking. The game loads it off the server thread, so it is not there
     * yet when this returns. Hold only a chunk that is built: the game would build a missing one, outside the pace
     * Satchel's land builder keeps for the whole server.
     */
    void hold(long chunk);

    /** Ends this owner's hold on {@code chunk}. */
    void letGo(long chunk);

    /** The dimension, for messages. */
    String name();
}
