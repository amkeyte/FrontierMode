package com.arryn.frontiermode.feral.common;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Feral's math that needs no world, so plain JUnit can test it: how many extra hostiles a spawn brings, and
 * the area around a player that their pack lives in.
 *
 * <p>Every hostile spawning outside the Frontier is Feral, unconditionally, and density (how many)
 * climbs with distance, plain linear and uncapped (wilds.md#feral: no bucketed tiers, just steadily
 * more). {@link #expectedDensityCount} has the same linear-in-distance shape as
 * {@code FrontierSicknessLogic.severityTarget}, deliberately not
 * {@code wildlifeDensityMultiplier}'s flattening curve. How dangerous a Feral mob is does not follow
 * distance: it is the {@code feral} rung of the stat ladder.
 *
 * <p>The formulas are baselines, not tuned against play.
 */
public final class FeralLogic {

    private FeralLogic() {}

    /**
     * Expected number of extra hostiles spawning alongside one that already spawned
     * {@code frontierDistance} blocks past the Frontier. Density scales with raw distance, not a
     * per-mob conversion chance: plain linear and uncapped, unlike
     * {@code FrontierSicknessLogic.wildlifeDensityMultiplier}'s flattening curve. This is a
     * real-valued <em>expectation</em>, not an integer count -- the caller turns it into an actual
     * spawn count (a whole part spawned unconditionally, a fractional remainder rolled once), the
     * standard way to get an unbiased integer count out of a continuous expected value.
     */
    public static double expectedDensityCount(int frontierDistance, double countScale) {
        if (frontierDistance <= 0) {
            return 0.0;
        }
        return frontierDistance * countScale;
    }

    /**
     * The area a player's pack lives in: a box {@code radius} blocks past the player's own block on every
     * axis, height included. Pack upkeep counts members in it and spawns them in it
     * ({@link #isInPackArea}), so a member it makes is always one it then counts.
     */
    public static AABB packArea(BlockPos playerPos, double radius) {
        return new AABB(playerPos).inflate(radius);
    }

    /** Whether a mob made to stand on {@code spot} has its feet inside {@code packArea}. */
    public static boolean isInPackArea(AABB packArea, BlockPos spot) {
        return packArea.contains(Vec3.atBottomCenterOf(spot));
    }

    /** Whether {@code spot} is at most {@code maxHeight} blocks above or below the player, however far off it is across. */
    public static boolean isNearInHeight(BlockPos playerPos, BlockPos spot, int maxHeight) {
        return Math.abs(spot.getY() - playerPos.getY()) <= maxHeight;
    }
}
