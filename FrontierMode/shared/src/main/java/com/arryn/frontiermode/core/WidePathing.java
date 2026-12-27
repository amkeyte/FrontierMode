package com.arryn.frontiermode.core;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/**
 * Walks a wide mob past the path node that vanilla would leave it standing on. {@code PathNavigation#followThePath}, as
 * the loader patches it (MC-94054), tests the mob against {@code node + (width + 1) / 2} with a reach of
 * {@code width / 2}. So a mob wider than 0.75 blocks that stands at a block's center, which is where it spawns and
 * where the path sends it ({@code node + (int) (width + 1) * 0.5}), is exactly on the edge of the reach, and float
 * rounding decides it is just outside. The path then never advances, the mob has no distance left to walk, and
 * vanilla's stuck check cannot fire at speed 0.
 *
 * <p>{@link #advanceIfOnWaypoint} advances the path by one node when the mob is on the very waypoint the move
 * controller is walking it to (the entity position {@code Path} itself computes), within the same reach vanilla uses.
 * Narrow mobs are left to vanilla. The Boss module's {@code Leash} and the Sentinels call it each tick.
 */
// see wiki frontiermode/architecture/boss/abilities § Leash and wide pathing
public final class WidePathing {

    // Vanilla's own threshold for the reach formula: wider than this, reach is half the width.
    private static final float WIDE = 0.75F;

    private WidePathing() {
    }

    public static void advanceIfOnWaypoint(Mob mob) {
        if (mob.getBbWidth() <= WIDE || !mob.onGround()) {
            return;
        }
        Path path = mob.getNavigation().getPath();
        if (path == null || path.isDone()) {
            return;
        }
        Vec3 waypoint = path.getNextEntityPos(mob);
        double reach = mob.getBbWidth() / 2.0;
        if (Math.abs(mob.getX() - waypoint.x) <= reach
                && Math.abs(mob.getZ() - waypoint.z) <= reach
                && Math.abs(mob.getY() - waypoint.y) < 1.0) {
            path.advance();
        }
    }
}
