package com.arryn.frontiermode.keeper.common.fixture;

import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.core.BlockPos;

/**
 * One pad that was built. It outlives its Keeper, and a later one may take it over.
 *
 * @param center the floor block under the Keeper's standing position
 * @param min    the low corner of the box the pad's blocks are in
 * @param max    the high corner, up to the top of its tallest post
 * @param core   the core's side
 * @param width  the core plus twice the largest push rolled
 * @param lit    whether the veins are lit
 */
// see wiki frontiermode/architecture/keeper/pad § The pad record
@PlatformBound(reason = "block position")
public record PadRecord(BlockPos center, BlockPos min, BlockPos max, int core, int width, boolean lit) {

    /** Whether {@code pos} is inside the pad's box. */
    public boolean holds(BlockPos pos) {
        return pos.getX() >= min.getX() && pos.getX() <= max.getX()
                && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }

    public PadRecord withLit(boolean lit) {
        return new PadRecord(center, min, max, core, width, lit);
    }
}
