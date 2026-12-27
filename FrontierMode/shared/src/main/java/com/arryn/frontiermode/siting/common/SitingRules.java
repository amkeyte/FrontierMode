package com.arryn.frontiermode.siting.common;

import com.arryn.satchel.common.tunable.Tunable;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The siting module's rules: the shared check of the ground, with its penalty for used ground, and every number that
 * check and the starting-site search read. Each number is a {@link Tunable} built at the read. Server side only.
 */
// see wiki frontiermode/architecture/siting
public final class SitingRules {

    // How far out flatnessScore() reads its four points, one in each compass direction.
    private static final int FLATNESS_SAMPLE_DISTANCE = 4;

    // How far the widest footprint any caller asks for, 3 x 3, reaches from its center.
    private static final int FOOTPRINT_REACH = 1;

    /** The farthest a check here reads from a candidate, in blocks: a footprint's edge column, and its flatness points. */
    public static final int SURVEY_REACH = FOOTPRINT_REACH + FLATNESS_SAMPLE_DISTANCE;

    // The height difference at which flatnessScore() answers 0 (steepest). Below it the score rises linearly to 1
    // (flat).
    private static final double FLATNESS_MAX_DELTA = 8.0;

    // The lowest flatness score a column of a footprint may have.
    private static final double FOOTPRINT_MIN_FLATNESS = 0.5;

    // Whether the first above-zero used-ground penalty has been logged. A static, so it logs once per launch,
    // not once per world.
    private static boolean usedGroundLogged;

    private SitingRules() {
    }

    /**
     * The resolved ground of {@code pos}'s column, whose chunk has to be loaded: a height read on one that is not answers
     * the world floor, which looks like the void.
     *
     * @throws IllegalStateException if the chunk is not loaded
     */
    public static BlockPos groundAt(Level level, BlockPos pos) {
        loadedChunk(level, pos);
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos);
    }

    // getChunkNow never waits, and neither loads nor generates. So a read outside the land a caller asked for is a crash
    // that names the position, and not a hitch.
    private static LevelChunk loadedChunk(Level level, BlockPos pos) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) {
            throw new IllegalStateException("[Siting] loadedChunk(): the land at " + pos.getX() + ", " + pos.getZ()
                    + " in " + level.dimension().location() + " is not loaded. Read it through SitingAPI.survey.");
        }
        return chunk;
    }

    /**
     * 0 (steepest) to 1 (flat) for a column: how far its height is from the ground a few blocks away in each compass
     * direction. A flat plateau scores near 1, a cliff edge near 0.
     */
    public static double flatnessScore(Level level, BlockPos candidate) {
        int centerY = groundAt(level, candidate).getY();

        int maxDelta = 0;
        int[][] offsets = {
                {FLATNESS_SAMPLE_DISTANCE, 0}, {-FLATNESS_SAMPLE_DISTANCE, 0},
                {0, FLATNESS_SAMPLE_DISTANCE}, {0, -FLATNESS_SAMPLE_DISTANCE}
        };
        for (int[] offset : offsets) {
            BlockPos neighbor = new BlockPos(
                    candidate.getX() + offset[0], candidate.getY(), candidate.getZ() + offset[1]);
            int neighborY = groundAt(level, neighbor).getY();
            maxDelta = Math.max(maxDelta, Math.abs(neighborY - centerY));
        }

        return Math.max(0.0, 1.0 - (maxDelta / FLATNESS_MAX_DELTA));
    }

    /**
     * 0 (safe) to 1 (worst) for a column. 1 is disqualifying: fluid at the surface, the world-floor
     * void, or no solid footing. Any other column scores the used-ground penalty, from 0 for a chunk
     * no player has spent time in up to {@link SitingRules#sitingUsedGroundMaxPenalty()} (below 1) for a
     * well-used one: a rank, never a veto. {@link SitingRules#footprintSuitable} ignores the penalty.
     */
    public static double hazardScore(Level level, BlockPos candidate) {
        if (disqualified(level, candidate)) {
            return 1.0;
        }
        return usedGroundPenalty(level, candidate);
    }

    /**
     * Whether the column has a hazard that rules it out:
     * <ul>
     * <li>the position itself is in a fluid;</li>
     * <li>the column bottoms out at the world floor, which is what the heightmap answers for the void;</li>
     * <li>the block underfoot isn't solid. A ravine or cave mouth that breaches the surface can pull the heightmap down
     * into open space well above the world floor, which the two checks above can't see.</li>
     * </ul>
     *
     * <p>The footprint check asks this directly, so it never pays the used-ground penalty.
     */
    private static boolean disqualified(Level level, BlockPos candidate) {
        if (!level.getBlockState(candidate).getFluidState().isEmpty()) {
            return true;
        }
        if (candidate.getY() <= level.getMinBuildHeight() + 1) {
            return true;
        }
        BlockPos below = candidate.below();
        return !level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    /** The penalty for the chunk's inhabited time; 0 with the rule off. */
    // see wiki frontiermode/architecture/siting § Used ground ranks lower
    private static double usedGroundPenalty(Level level, BlockPos candidate) {
        double maxPenalty = sitingUsedGroundMaxPenalty();
        if (maxPenalty <= 0.0) {
            return 0.0;
        }
        long inhabitedTime = loadedChunk(level, candidate).getInhabitedTime();
        int fullTicks = sitingUsedGroundFullTicks();
        double penalty = SitingMath.usedGroundPenalty(inhabitedTime, fullTicks, maxPenalty);
        if (penalty > 0.0 && !usedGroundLogged) {
            usedGroundLogged = true;
            OUT.debug("[Siting] hazardScore(): used-ground penalty above 0 for the first time, " + inhabitedTime
                    + " inhabited ticks at " + candidate.getX() + ", " + candidate.getZ() + " scores " + penalty
                    + " (full at " + fullTicks + " ticks, max " + maxPenalty + ")");
        }
        return penalty;
    }

    /**
     * Whether every column of a {@code size x size} area centered on {@code center} is flat enough and free of hazards,
     * with {@code clearance} blocks of air above it.
     */
    public static boolean footprintSuitable(Level level, BlockPos center, int size, int clearance) {
        int half = size / 2;
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                BlockPos column = center.offset(dx, 0, dz);
                BlockPos ground = groundAt(level, column);

                if (disqualified(level, ground)) {
                    return false;
                }
                if (flatnessScore(level, ground) < FOOTPRINT_MIN_FLATNESS) {
                    return false;
                }
                for (int dy = 1; dy <= clearance; dy++) {
                    if (!level.getBlockState(ground.above(dy)).isAir()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** How many logs the first Border's disc must hold, so there is wood without a trip into the Wilds. */
    public static int startingSiteMinLogs() {
        return new Tunable("startingSiteMinLogs", 0, 100, 5).intValue();
    }

    /** How far below each column's surface the log count looks, to find trunks under leaves. */
    public static int startingSiteLogDepth() {
        return new Tunable("startingSiteLogDepth", 1, 32, 12).intValue();
    }

    /** The share of the disc's columns that may have a fluid as their surface block. */
    public static double startingSiteMaxWater() {
        return new Tunable("startingSiteMaxWater", 0f, 1f, 0.3f).floatValue();
    }

    /** Columns that must have natural stone within {@link SitingRules#startingSiteStoneDepth()} of the surface. */
    public static int startingSiteMinStoneColumns() {
        return new Tunable("startingSiteMinStoneColumns", 0, 500, 10).intValue();
    }

    /** How far below a column's surface natural stone counts, to be reached without tools. */
    public static int startingSiteStoneDepth() {
        return new Tunable("startingSiteStoneDepth", 0, 16, 4).intValue();
    }

    /** Blocks from one ring of candidates to the next. */
    public static int startingSiteRingStep() {
        return new Tunable("startingSiteRingStep", 16, 1000, 100).intValue();
    }

    /** The farthest ring searched, in blocks from vanilla's own spawn. */
    public static int startingSiteSearchLimit() {
        return new Tunable("startingSiteSearchLimit", 100, 10000, 1500).intValue();
    }

    /**
     * How many full checks to run before taking the best one seen. Each generates a disc, so this is what bounds the
     * search in time.
     */
    public static int startingSiteMaxFullChecks() {
        return new Tunable("startingSiteMaxFullChecks", 1, 200, 24).intValue();
    }

    /** The nearest a Keeper's pad search samples to its Border's center, as a share of the radius. */
    public static double keeperRangeMin() {
        return new Tunable("keeperRangeMin", 0f, 1f, 0.6f).floatValue();
    }

    /** The farthest a Keeper's pad search reaches from its Border's center, as a share of the radius. */
    public static double keeperRangeMax() {
        return new Tunable("keeperRangeMax", 0f, 1f, 0.9f).floatValue();
    }

    /** Ticks players must have spent in a chunk for its used-ground penalty to reach the maximum. */
    public static int sitingUsedGroundFullTicks() {
        return new Tunable("sitingUsedGroundFullTicks", 1, 3600000, 12000).intValue();
    }

    /** The most a chunk's used ground adds to a column's hazard score; 0 turns the rule off. */
    public static double sitingUsedGroundMaxPenalty() {
        return new Tunable("sitingUsedGroundMaxPenalty", 0f, 0.9f, 0.5f).floatValue();
    }
}
