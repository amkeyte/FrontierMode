package com.arryn.satchel.common.land;

import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Builds land that does not exist yet without making the server wait for it: what is behind {@code
 * Satchel.requestLand}. The server's foundation holds one; the client's has none.
 */
public interface LandBuilder {

    /** See {@code Satchel.requestLand}. */
    LandRequest request(Level level, List<ChunkPos> chunks);

    /**
     * {@link #request} without asking whether the land is built already, so every chunk that is not loaded is really
     * ordered. For SatchelHealth, which has to see an order placed in every session.
     */
    LandRequest requestUnchecked(Level level, List<ChunkPos> chunks);

    /** One server tick, after the pulse. */
    void tick();

    /** The level is unloading: ends its requests and releases its chunks. */
    void levelUnloaded(Level level);

    /** The server is stopping: ends every request and releases every chunk. */
    void reset();
}
