package com.arryn.frontiermode.feral.common;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Feral's math, free of any world so that a test needs no game: how many extra hostiles a spawn brings, and the area
 * around a player that their pack lives in.
 *
 * <p>Every hostile that spawns outside the Frontier is Feral, and distance decides only how many there are
 * ({@link #expectedDensityCount}). How dangerous one is does not follow distance: that is the {@code feral} rung of the
 * stat ladder.
 */
// see wiki frontiermode/architecture/feral/spawning § The spawn decision
public final class FeralLogic {

    private FeralLogic() {}

    /**
     * The expected number of extra hostiles beside one that spawned {@code frontierDistance} blocks past the Frontier.
     * It grows in a straight line with distance and has no cap, unlike
     * {@code FrontierSicknessLogic.wildlifeDensityMultiplier}, which flattens out.
     *
     * <p>It is an expectation and not a count. The caller spawns the whole part and rolls once for the fraction, which
     * gives whole counts that average to it.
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
