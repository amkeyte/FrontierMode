package com.arryn.frontiermode.keeper;

import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.border.common.fixture.Border;
import com.arryn.frontiermode.keeper.common.PlacementSearch;
import com.arryn.frontiermode.keeper.common.fixture.KeeperFixture;
import com.arryn.frontiermode.keeper.common.fixture.KeeperRecord;
import com.arryn.frontiermode.siting.SitingAPI;
import com.arryn.frontiermode.siting.common.GroundSurvey;
import com.arryn.frontiermode.siting.common.SurveyState;
import com.arryn.satchel.common.monitor.Measure;
import com.arryn.satchel.common.util.Ids;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

import java.util.Optional;
import java.util.UUID;

/**
 * Where a Keeper goes (wiki/frontiermode/architecture/keeper/creation.md § Placement): the ring its spots are drawn in
 * (the two edges are Siting's, {@link SitingAPI#keeperInnerRadius} and {@link SitingAPI#keeperOuterRadius}), the snap to
 * a chunk's center, how many spots are read, and the fixed-height fallback. Siting gets each spot's land and scores it.
 */
public final class KeeperPlacement {

    // How many spots a round of the search reads. A Border in rough country can have most of its spots disqualified, so
    // fewer would too often find none that is safe.
    private static final int SPOTS_PER_ROUND = 20;

    // How many rounds the search may take from ROUNDS_FROM on: another one each time a round finds no safe spot. A Keeper
    // on a disqualified spot may be out of reach, and then nothing grows the path again.
    private static final int MAX_ROUNDS = 5;
    private static final int ROUNDS_FROM = 15;

    // Y used when every spot scores hazardous -- see winner()'s fallback branch.
    private static final int FALLBACK_Y = 64;

    // The read of one spot, a line of its own in the monitor's report (Code Conventions, Measure goes around a loop).
    private static final Measure PAD_SEARCH = Measure.named("frontiermode:pad search");

    // How many times a spot in water, or in a chunk this search has scored, is drawn again. The bound is what lets a Border
    // that is all ocean, or has fewer chunks than a round has spots, still finish.
    private static final int MAX_REDRAWS = 8;

    private KeeperPlacement() {
    }

    /**
     * One step of the search for {@code keeper}'s place in {@code border}: it opens a survey of the next spot, or waits
     * for the one that is open, or reads its spot and lets the land go. Empty until the last spot is read, then the full
     * position (X, resolved Y, Z), with nothing left for materialization to check. The search and its open survey are kept
     * in {@code keepers}. The randomness is the level's own.
     */
    static Optional<BlockPos> searchStep(Level level, Border border, KeeperFixture keepers, KeeperRecord keeper) {
        UUID bossId = keeper.bossId();
        PlacementSearch<BlockPos> search = keepers.searchFor(bossId,
                () -> new PlacementSearch<>(SPOTS_PER_ROUND, roundsFor(KeeperAPI.pathPositionOf(keeper))));

        Optional<GroundSurvey> open = keepers.survey(bossId);
        if (open.isEmpty()) {
            keepers.keepSurvey(bossId, SitingAPI.survey(level, drawSpot(level, border, search)));
            return Optional.empty();
        }
        GroundSurvey survey = open.get();
        if (survey.poll() != SurveyState.READY) {
            return Optional.empty();
        }
        PAD_SEARCH.run(() -> readSpot(level, survey.spot(), search));
        PAD_SEARCH.count(1);
        keepers.releaseSurvey(bossId);

        return search.isOver() ? Optional.of(winner(border, search)) : Optional.empty();
    }

    private static int roundsFor(int pathPosition) {
        return pathPosition >= ROUNDS_FROM ? MAX_ROUNDS : 1;
    }

    // The next spot to read. The last draw is kept whatever it is. Neither test reads any ground, so a redraw costs nothing.
    private static BlockPos drawSpot(Level level, Border border, PlacementSearch<BlockPos> search) {
        // The next Border centers on this Keeper's place, so one near the middle would barely move it, and successive
        // Borders would nest instead of the path crawling outward: spots come from an outer ring. It stops short of the
        // edge so that a pad does not lie across the Border's line.
        int innerRadius = SitingAPI.keeperInnerRadius(border.radius());
        int outerRadius = SitingAPI.keeperOuterRadius(border.radius());

        RandomSource random = level.getRandom();
        BlockPos spot = null;
        for (int draw = 0; draw <= MAX_REDRAWS; draw++) {
            BlockPos sample = BorderAPI.MATH.randomPointInAnnulus(random, border.center(), innerRadius, outerRadius);
            spot = snapped(sample, border.center(), innerRadius, outerRadius);
            if (!search.hasScored(chunkOf(spot)) && !isWater(SitingAPI.biomeAt(level, spot))) {
                break;
            }
        }
        return spot;
    }

    /**
     * {@code sample} moved to its chunk's center, where all that is read of it lies in one chunk, unless that is outside
     * the ring around {@code center}. A snap can move a point about 11 blocks: enough to leave a small Border, or to land
     * back on its center, where the last pad is.
     */
    public static BlockPos snapped(BlockPos sample, BlockPos center, int innerRadius, int outerRadius) {
        BlockPos middle = new BlockPos((sample.getX() >> 4) * 16 + 8, sample.getY(), (sample.getZ() >> 4) * 16 + 8);
        long dx = middle.getX() - center.getX();
        long dz = middle.getZ() - center.getZ();
        long distanceSq = dx * dx + dz * dz;
        boolean inRing = distanceSq >= (long) innerRadius * innerRadius && distanceSq <= (long) outerRadius * outerRadius;
        return inRing ? middle : sample;
    }

    // A beach is dry ground, so it does not count.
    private static boolean isWater(Holder<Biome> biome) {
        return biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER);
    }

    private static void readSpot(Level level, BlockPos spot, PlacementSearch<BlockPos> search) {
        BlockPos ground = SitingAPI.groundAt(level, spot);
        double hazard = SitingAPI.hazardScore(level, ground);
        double score = SitingAPI.flatnessScore(level, ground) - hazard;

        // A disqualifying hazard (fluid, world-floor void, or no solid footing -- see SitingAPI.hazardScore's own doc) never
        // wins a real place, however it scores: an empty column reads as flat, since every sample lands on the same
        // "nothing found" height, and would otherwise put a Keeper in open space at the world's floor.
        search.offer(chunkOf(spot), ground, score, hazard < 1.0);
    }

    private static BlockPos winner(Border border, PlacementSearch<BlockPos> search) {
        Optional<BlockPos> bestSafe = search.bestSafe();
        if (bestSafe.isPresent()) {
            return bestSafe.get();
        }

        // Every spot was disqualified. The best of them keeps its X and Z at a fixed height, since its own is often the
        // world's floor, which reads as perfectly flat. The Keeper may end up in the ground or over water, but never in the
        // void, and the log says so the moment it happens.
        BlockPos bestAny = search.bestAny();
        BlockPos fallback = new BlockPos(bestAny.getX(), FALLBACK_Y, bestAny.getZ());
        OUT.warn("[Keeper] searchStep(): all " + search.read() + " spots in " + search.round() + " round(s) for border "
                + Ids.shortId(border.id()) + " scored hazardous -- placing at " + fallback.getX() + ", "
                + fallback.getY() + ", " + fallback.getZ() + " anyway (fixed-height fallback; the best spot's own"
                + " height is " + bestAny.getY() + ").");
        return fallback;
    }

    private static long chunkOf(BlockPos pos) {
        return ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4);
    }
}
