package com.arryn.frontiermode.structure;

import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.border.common.fixture.Border;
import com.arryn.frontiermode.boss.BossAPI;
import com.arryn.frontiermode.boss.common.fixture.BossRecord;
import com.arryn.frontiermode.keeper.KeeperAPI;
import com.arryn.frontiermode.keeper.common.fixture.KeeperRecord;
import com.arryn.frontiermode.siting.SitingAPI;
import com.arryn.frontiermode.siting.common.GroundSurvey;
import com.arryn.frontiermode.siting.common.SurveyState;
import com.arryn.frontiermode.structure.common.fixture.CairnFixture;
import com.arryn.frontiermode.structure.common.CairnPlacement;
import com.arryn.frontiermode.structure.common.fixture.CairnRecord;
import com.arryn.frontiermode.structure.common.CairnRules;
import com.arryn.satchel.common.util.Ids;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;

import java.util.Optional;

/**
 * Places a Cairn: one candidate spot at a time per Cairn, built when the spot passes every rule. Tuning
 * (not tuned against play, like every other tunable in this codebase) is this
 * module's own build decisions, not part of any wiki-ratified contract.
 */
final class CairnPlacer {

    static final int PAD_SIZE = 3;
    static final int PILLAR_HEIGHT = 3; // 2 Mossy Cobblestone + 1 cap
    private static final int FOOTPRINT_CLEARANCE = SitingAPI.FOOTPRINT_CLEARANCE; // the one shared number (siting.md)

    /**
     * Draws placement candidates and the dead-boss pulse sphere's point, on the server, and nothing is
     * derived from it later.
     */
    static final RandomSource RNG = RandomSource.create();

    private CairnPlacer() {
    }

    /**
     * One step of a Cairn's placement (cairn.md § Placement): it draws a candidate, a point 50-100% of the
     * boss's home Border radius from the boss, and opens a survey of it, or waits for the one that is open, or
     * reads its spot and builds there. A candidate that fails any rule is dropped and a new point is drawn
     * next tick; after {@code cairnMaxAttempts} of them the Cairn gives up. Unlike Boss's own
     * materialization, a Cairn does not wait for a player: it can sit most of a Border radius from any.
     */
    static void placementStep(Level level, CairnFixture fixture, CairnRecord record) {
        Optional<BossRecord> bossOpt = BossAPI.bosses(level).flatMap(f -> f.get(record.bossId()));
        Optional<KeeperRecord> keeperOpt = KeeperAPI.keepers(level).flatMap(f -> f.get(record.bossId()));
        // An entry without its Keeper record is not whole: it waits. A deleted boss's Cairn waits for good, so no land is
        // kept for it.
        if (bossOpt.isEmpty() || keeperOpt.isEmpty()) {
            fixture.releaseSurvey(record.cairnId());
            return;
        }
        BossRecord boss = bossOpt.get();
        KeeperRecord keeper = keeperOpt.get();
        Optional<Border> homeOpt = keeper.borderId()
                .flatMap(id -> BorderAPI.CRUD(level).flatMap(c -> c.get(id)));
        // bordersContaining throws while the Border facet isn't resolvable; stand by instead.
        if (homeOpt.isEmpty() || BorderAPI.RULES(level).isEmpty()) {
            return;
        }

        Optional<GroundSurvey> open = fixture.survey(record.cairnId());
        if (open.isEmpty()) {
            int radius = homeOpt.get().radius();
            BlockPos candidate = CairnPlacement.intoChunk(BorderAPI.MATH.randomPointInAnnulus(RNG, boss.position(),
                    CairnPlacement.innerRadius(radius), CairnPlacement.outerRadius(radius)));
            if (worthReading(level, candidate)) {
                fixture.keepSurvey(record.cairnId(), SitingAPI.survey(level, candidate));
            } else {
                rejectCandidate(fixture, record, keeper);
            }
            return;
        }
        GroundSurvey survey = open.get();
        if (survey.poll() != SurveyState.READY) {
            return;
        }

        BlockPos ground = SitingAPI.groundAt(level, survey.spot());
        boolean suitable = SitingAPI.footprintSuitable(level, ground, PAD_SIZE, FOOTPRINT_CLEARANCE);
        if (suitable) {
            // In this same tick, while the survey holds its land.
            buildStructure(level, ground);
        }
        fixture.releaseSurvey(record.cairnId());
        if (!suitable) {
            rejectCandidate(fixture, record, keeper);
            return;
        }
        fixture.updateAnchor(record.cairnId(), ground);

        OUT.info("[Structure] Cairn " + Ids.shortId(record.cairnId()) + " placed for boss "
                + Ids.shortId(record.bossId()) + " at " + ground.getX() + ", "
                + ground.getY() + ", " + ground.getZ());
    }

    /**
     * Whether {@code candidate} passes the rules that need no land: it is claimed ground (a Border contains it --
     * never the Wilds), and in neither an ocean nor a river. A beach is dry ground, so it passes.
     */
    private static boolean worthReading(Level level, BlockPos candidate) {
        if (BorderAPI.bordersContaining(level, candidate).isEmpty()) {
            return false;
        }
        Holder<Biome> biome = SitingAPI.biomeAt(level, candidate);
        return !biome.is(BiomeTags.IS_OCEAN) && !biome.is(BiomeTags.IS_RIVER);
    }

    /** Counts a dropped candidate against {@code record}; at {@code cairnMaxAttempts} the Cairn gives up. */
    private static void rejectCandidate(CairnFixture fixture, CairnRecord record, KeeperRecord keeper) {
        int failed = fixture.recordFailedCandidate(record.cairnId());
        int max = CairnRules.cairnMaxAttempts();
        if (failed < max) {
            return;
        }

        fixture.remove(record.cairnId());
        long placed = fixture.forBoss(keeper.bossId()).stream().filter(CairnRecord::placed).count();
        OUT.warn("[Structure] A Cairn for boss " + Ids.shortId(keeper.bossId()) + " found no ground after "
                + max + " candidates and was dropped; " + placed + " of "
                + CairnPlacement.count(keeper.pathPosition()) + " placed.");
    }

    /**
     * Places the pad's floor blocks and clears the air above them. Every pad cell is built at the
     * <em>center</em> candidate's resolved ground height, but {@code footprintSuitable}'s own
     * flatness tolerance allows real height variation across the 3x3 area -- so on uneven terrain,
     * a non-center cell's original, taller ground can leave solid leftover blocks sitting right
     * above the new pad surface, which a debug-teleported player standing on an edge cell would
     * suffocate in. Matches {@code PadBuilder} (the Keeper's pad),
     * which clears air above every cell for the identical reason, not just the one the pillar
     * sits on.
     */
    private static void buildStructure(Level level, BlockPos ground) {
        int half = PAD_SIZE / 2;
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                BlockPos cell = ground.offset(dx, 0, dz);
                level.setBlock(cell, Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 2);
                for (int dy = 1; dy <= FOOTPRINT_CLEARANCE; dy++) {
                    level.setBlock(cell.above(dy), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        level.setBlock(ground.above(1), Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 2);
        level.setBlock(ground.above(2), Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 2);
        level.setBlock(ground.above(PILLAR_HEIGHT), StructureRegisters.CAIRN_CAP.get().defaultBlockState(), 2);
    }
}
