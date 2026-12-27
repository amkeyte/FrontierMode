package com.arryn.frontiermode.siting;

import com.arryn.frontiermode.core.LandHold;
import com.arryn.frontiermode.core.server.ServerLandHold;
import com.arryn.frontiermode.siting.common.GroundSurvey;
import com.arryn.frontiermode.siting.common.SitingMath;
import com.arryn.frontiermode.siting.common.SitingRules;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.land.LandRequest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

import java.util.List;
import java.util.Optional;

/**
 * The siting module's public surface: whether ground is good, how to get its land ready to read, and where to look.
 * Server side only. The Keeper, the structure module (Cairns) and the starting-site search use it. It uses Border for
 * geometry, and Border never uses it.
 */
// see wiki frontiermode/architecture/siting
public final class SitingAPI {

    /** The one shared clearance, in blocks: a Keeper's standing room and a Cairn's 3-tall pillar plus a spare. */
    public static final int FOOTPRINT_CLEARANCE = 5;

    private SitingAPI() {
    }

    /**
     * Opens a survey of {@code spot} that reaches as far as any check here reads from it. Ask {@link #groundAt},
     * {@link #flatnessScore}, {@link #hazardScore} and {@link #footprintSuitable} about the spot once it is ready, then
     * release it. One spot at a time: release the last survey before the next is opened.
     */
    public static GroundSurvey survey(Level level, BlockPos spot) {
        return survey(level, spot, SitingRules.SURVEY_REACH);
    }

    /**
     * Opens a survey of every chunk with a block within {@code reach} of {@code spot}, in x and z. A caller that builds on
     * the land asks for one block more than it builds, since placing a block makes the game look at the ones beside it.
     */
    public static GroundSurvey survey(Level level, BlockPos spot, int reach) {
        List<ChunkPos> chunks = SitingMath.chunksWithin(spot, reach);
        LandHold hold = ServerLandHold.of(level);
        boolean loaded = chunks.stream().allMatch(chunk -> hold.isLoaded(chunk.toLong()));
        Optional<LandRequest> request = loaded ? Optional.empty() : Optional.of(Satchel.requestLand(level, chunks));
        return new GroundSurvey(spot, chunks, hold, request);
    }

    /**
     * The biome at {@code spot}, at sea level, asked of the biome source: it builds and loads nothing, so a search can
     * pass over a spot before asking for its land. {@code Level.getBiome} looks for the chunk first, and can wait for it.
     */
    public static Holder<Biome> biomeAt(Level level, BlockPos spot) {
        return level.getUncachedNoiseBiome(QuartPos.fromBlock(spot.getX()), QuartPos.fromBlock(level.getSeaLevel()),
                QuartPos.fromBlock(spot.getZ()));
    }

    /**
     * The resolved ground of {@code pos}'s column. A candidate's ground comes from here.
     *
     * @throws IllegalStateException if the column's chunk is not loaded
     */
    public static BlockPos groundAt(Level level, BlockPos pos) {
        return SitingRules.groundAt(level, pos);
    }

    /** 0 (steepest) to 1 (flat) for {@code ground}'s immediate footprint. */
    public static double flatnessScore(Level level, BlockPos ground) {
        return SitingRules.flatnessScore(level, ground);
    }

    /** 0 (safe) to 1 (worst, disqualifying) for {@code ground}. */
    public static double hazardScore(Level level, BlockPos ground) {
        return SitingRules.hazardScore(level, ground);
    }

    /**
     * Whether every column of a {@code size x size} area is flat enough and free of hazards, with {@code clearance}
     * blocks of air above it.
     */
    public static boolean footprintSuitable(Level level, BlockPos center, int size, int clearance) {
        return SitingRules.footprintSuitable(level, center, size, clearance);
    }

    /** The far edge of the ring a Keeper's pad may go in, in blocks, for a Border of {@code radius}. */
    public static int keeperOuterRadius(int radius) {
        return (int) Math.round(radius * SitingRules.keeperRangeMax());
    }

    /** The near edge of that ring. Never past the far one, whatever the two Tunables say. */
    public static int keeperInnerRadius(int radius) {
        return Math.min(keeperOuterRadius(radius), (int) Math.round(radius * SitingRules.keeperRangeMin()));
    }

    /** Eight points per ring at {@code step}, {@code 2 x step}, ... out to {@code limit}, nearest ring first. */
    public static List<BlockPos> ringCandidates(BlockPos origin, int step, int limit) {
        return SitingMath.ringCandidates(origin, step, limit);
    }
}
