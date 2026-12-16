package com.arryn.satchel.common.land;

import java.util.concurrent.CompletableFuture;

/**
 * One dimension as the game answers for it: everything {@link LandWork} needs of a running game. Chunks are packed as
 * {@code ChunkPos.asLong} packs them.
 */
public interface LandGround {

    /** The dimension, for messages. */
    String name();

    /** Whether the chunk is built and loaded. Never waits. */
    boolean isLoaded(long chunk);

    /** Has the game build the chunk and keep it loaded until {@link #release}. Never waits. */
    void order(long chunk);

    /** Lets go of a chunk that was ordered, whether or not it is built. */
    void release(long chunk);

    /**
     * Whether the save file holds the chunk built, read off the server thread. A read that fails answers false. It may
     * never answer once the server is closing.
     */
    CompletableFuture<Boolean> isSaved(long chunk);
}
