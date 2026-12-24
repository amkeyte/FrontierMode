package com.arryn.frontiermode.keeper;

import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.border.common.fixture.Border;
import com.arryn.frontiermode.boss.BossAPI;
import com.arryn.frontiermode.boss.common.fixture.BossRecord;
import com.arryn.frontiermode.keeper.common.KeeperRules;
import com.arryn.frontiermode.keeper.common.OldPads;
import com.arryn.frontiermode.keeper.common.PadSizes;
import com.arryn.frontiermode.keeper.common.PlacementSearch;
import com.arryn.frontiermode.keeper.common.fixture.KeeperFixture;
import com.arryn.frontiermode.keeper.common.fixture.KeeperRecord;
import com.arryn.frontiermode.keeper.common.fixture.PadRecord;
import com.arryn.frontiermode.keeper.server.KeeperPads;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Where a Keeper goes (wiki/frontiermode/architecture/keeper/creation.md § Placement): its anchor, which the path grows
 * from, and its position, on an old pad near the anchor or at the anchor itself. This is the ring its spots are drawn in
 * (the two edges are Siting's, {@link SitingAPI#keeperInnerRadius} and {@link SitingAPI#keeperOuterRadius}), the snap to
 * a chunk's center, how many spots are read, the old pads, and the fixed-height fallback. Siting gets each spot's land
 * and scores it.
 */
public final class KeeperPlacement {

    // How many spots a round of the search reads. A Border in rough country can have most of its spots disqualified, so
    // fewer would too often find none that is safe.
    private static final int SPOTS_PER_ROUND = 20;

    // How many rounds the search may take from ROUNDS_FROM on: another one each time a round finds no safe spot. A Keeper
    // on a disqualified spot may be out of reach, and then nothing grows the path again.
    private static final int MAX_ROUNDS = 5;
    private static final int ROUNDS_FROM = 15;

    // Y used when every spot scores hazardous -- see anchor().
    private static final int FALLBACK_Y = 64;

    // What a crowded spot scores lower: more than any two scores differ, so it loses to every safe spot that is clear.
    private static final double CROWDED_PENALTY = 2.0;

    /**
     * How far around its center a pad needs land: no block of one is more than 6 away, and placing a block makes the game
     * look at the ones beside it.
     */
    static final int PAD_REACH = 7;

    // The read of one spot, a line of its own in the monitor's report (Code Conventions, Measure goes around a loop).
    private static final Measure PAD_SEARCH = Measure.named("frontiermode:pad search");

    // How many times a spot in water, too near an old pad, or in a chunk this search has scored is drawn again. The bound
    // is what lets a Border that is all ocean, or has fewer chunks than a round has spots, still finish.
    private static final int MAX_REDRAWS = 8;

    private KeeperPlacement() {
    }

    /**
     * One step of the search for {@code keeper}'s place in {@code border}: it opens a survey of the next spot, or waits
     * for the one that is open, or reads its spot and lets the land go. The last spot read settles the anchor. With an old
     * pad in reach that the Keeper can take, that pad's center is surveyed next, and one that is built over is ruled out
     * and the search starts over. Empty until it ends: then the anchor is on the Keeper's record and the answer is the
     * full position, with nothing left for materialization to check. The search, its open survey and the sizes of pad it
     * goes by are kept in {@code keepers}, so its first step alone reads the pad file. The randomness is the level's own.
     */
    static Optional<BlockPos> searchStep(Level level, Border border, KeeperFixture keepers, KeeperRecord keeper) {
        UUID bossId = keeper.bossId();
        PlacementSearch<BlockPos> search = keepers.searchFor(bossId,
                () -> new PlacementSearch<>(SPOTS_PER_ROUND, roundsFor(KeeperAPI.pathPositionOf(keeper))));
        PadSizes sizes = keepers.padSizesFor(bossId, () -> KeeperPads.sizes(level, keeper));

        Optional<GroundSurvey> open = keepers.survey(bossId);
        if (open.isEmpty()) {
            OldPads pads = oldPads(level, border, keepers, keeper, sizes);
            keepers.keepSurvey(bossId, SitingAPI.survey(level, drawSpot(level, border, search, pads)));
            return Optional.empty();
        }
        GroundSurvey survey = open.get();
        if (survey.poll() != SurveyState.READY) {
            return Optional.empty();
        }
        OldPads pads = oldPads(level, border, keepers, keeper, sizes);
        if (search.isOver()) {
            return lookAtPad(level, survey.spot(), pads, anchor(search), keepers, keeper);
        }
        PAD_SEARCH.run(() -> readSpot(level, survey.spot(), search, pads));
        PAD_SEARCH.count(1);
        keepers.releaseSurvey(bossId);
        if (!search.isOver()) {
            return Optional.empty();
        }

        BlockPos anchor = anchor(search);
        if (search.bestSafe().isEmpty()) {
            OUT.warn("[Keeper] searchStep(): all " + search.read() + " spots in " + search.round()
                    + " round(s) for border " + Ids.shortId(border.id()) + " scored hazardous -- the anchor is "
                    + at(anchor) + " anyway (fixed-height fallback; the best spot's own height is "
                    + search.bestAny().getY() + ").");
        }
        Optional<PadRecord> pad = pads.inReachOf(anchor);
        if (pad.isPresent()) {
            keepers.keepSurvey(bossId, SitingAPI.survey(level, pad.get().center(), PAD_REACH));
            return Optional.empty();
        }
        keepers.setAnchor(bossId, anchor);
        return Optional.of(anchor);
    }

    // The anchor is settled and the land of the old pad in reach of it is loaded: take the pad, or rule it out. It is
    // checked again, since another Keeper may have taken it while the land was on its way.
    private static Optional<BlockPos> lookAtPad(Level level, BlockPos center, OldPads pads, BlockPos anchor,
                                                KeeperFixture keepers, KeeperRecord keeper) {
        UUID bossId = keeper.bossId();
        boolean taken = pads.canTake(center) && hasRoom(level, center, keeper);
        keepers.releaseSurvey(bossId);
        if (!taken) {
            OUT.debug("[Keeper] lookAtPad(): the pad at " + at(center) + " is built over or gone to another Keeper --"
                    + " bossId=" + Ids.shortId(bossId) + " looks for its anchor again.");
            keepers.ruleOutPad(bossId, center);
            return Optional.empty();
        }
        OUT.info("[Keeper] lookAtPad(): bossId=" + Ids.shortId(bossId) + " takes the old pad at " + at(center)
                + ", near its anchor " + at(anchor) + ".");
        keepers.setAnchor(bossId, anchor);
        return Optional.of(center.above());
    }

    // Whether the room the Keeper's body takes up, standing on the pad's center, holds no solid block and no fluid. What
    // has nothing to bump into does not count, a torch or a flower, and neither do the three Galena blocks a Keeper walks
    // through, since the pad's own kit may stand there. A block of pad floor does.
    private static boolean hasRoom(Level level, BlockPos center, KeeperRecord keeper) {
        // A hair smaller, so that a block the body only touches is not in the way.
        AABB room = KeeperBodies.body(keeper.body()).getEntityType("entityType").getDimensions()
                .scale(KeeperBodies.keeperScale(keeper))
                .makeBoundingBox(center.getX() + 0.5, center.getY() + 1, center.getZ() + 0.5)
                .deflate(1.0E-4);
        return BlockPos.betweenClosedStream(room).noneMatch(pos -> {
            BlockState state = level.getBlockState(pos);
            boolean passable = KeeperAPI.isGalena(state) && !state.is(KeeperRegisters.PAD_FLOOR.get());
            return !state.getFluidState().isEmpty() || !passable && Shapes.joinIsNotEmpty(
                    state.getCollisionShape(level, pos).move(pos.getX(), pos.getY(), pos.getZ()), Shapes.create(room),
                    BooleanOp.AND);
        });
    }

    private static OldPads oldPads(Level level, Border border, KeeperFixture keepers, KeeperRecord keeper,
                                   PadSizes sizes) {
        List<BlockPos> living = BossAPI.bosses(level).orElseThrow().all().stream()
                .filter(record -> record.alive() && record.positioned())
                .map(BossRecord::position)
                .toList();
        return new OldPads(keepers.pads(), living, keepers.ruledOutPads(keeper.bossId()), border.center(),
                SitingAPI.keeperOuterRadius(border.radius()), KeeperRules.padReuseRange(),
                KeeperAPI.isMilestone(keeper), sizes.core(), sizes.widest());
    }

    private static int roundsFor(int pathPosition) {
        return pathPosition >= ROUNDS_FROM ? MAX_ROUNDS : 1;
    }

    // The next spot to read. The last draw is kept whatever it is. No test here reads any ground, so a redraw costs nothing.
    private static BlockPos drawSpot(Level level, Border border, PlacementSearch<BlockPos> search, OldPads pads) {
        // The next Border centers on this Keeper's anchor, so one near the middle would barely move it, and successive
        // Borders would nest instead of the path crawling outward: spots come from an outer ring. It stops short of the
        // edge so that a pad does not lie across the Border's line.
        int innerRadius = SitingAPI.keeperInnerRadius(border.radius());
        int outerRadius = SitingAPI.keeperOuterRadius(border.radius());

        RandomSource random = level.getRandom();
        BlockPos spot = null;
        for (int draw = 0; draw <= MAX_REDRAWS; draw++) {
            BlockPos sample = BorderAPI.MATH.randomPointInAnnulus(random, border.center(), innerRadius, outerRadius);
            spot = snapped(sample, border.center(), innerRadius, outerRadius);
            if (!search.hasScored(chunkOf(spot)) && !pads.crowded(spot) && !isWater(SitingAPI.biomeAt(level, spot))) {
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

    private static void readSpot(Level level, BlockPos spot, PlacementSearch<BlockPos> search, OldPads pads) {
        BlockPos ground = SitingAPI.groundAt(level, spot);
        double hazard = SitingAPI.hazardScore(level, ground);
        double score = SitingAPI.flatnessScore(level, ground) - hazard - (pads.crowded(spot) ? CROWDED_PENALTY : 0.0);

        // A disqualifying hazard (fluid, world-floor void, or no solid footing -- see SitingAPI.hazardScore's own doc) never
        // wins a real place, however it scores: an empty column reads as flat, since every sample lands on the same
        // "nothing found" height, and would otherwise put a Keeper in open space at the world's floor.
        search.offer(chunkOf(spot), ground, score, hazard < 1.0);
    }

    // What a search that is over found. With every spot disqualified, the best of them keeps its X and Z at a fixed height,
    // since its own is often the world's floor, which reads as perfectly flat. The Keeper may end up in the ground or over
    // water, but never in the void.
    private static BlockPos anchor(PlacementSearch<BlockPos> search) {
        return search.bestSafe().orElseGet(() ->
                new BlockPos(search.bestAny().getX(), FALLBACK_Y, search.bestAny().getZ()));
    }

    private static String at(BlockPos pos) {
        return pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
    }

    private static long chunkOf(BlockPos pos) {
        return ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4);
    }
}
