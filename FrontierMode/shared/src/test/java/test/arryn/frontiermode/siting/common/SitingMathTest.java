package test.arryn.frontiermode.siting.common;

import com.arryn.frontiermode.siting.common.SitingMath;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The ring candidates (where to look), the chunks a survey takes, and the starting-site verdict (how a disc is judged).
 */
// see wiki frontiermode/architecture/siting § Where to look: candidate generators, § Judging a candidate
class SitingMathTest {

    private static final SitingMath.Requirements NEED = new SitingMath.Requirements(5, 0.3, 10);

    @Test
    void eight_points_per_ring_nearest_ring_first() {
        List<BlockPos> ring = SitingMath.ringCandidates(BlockPos.ZERO, 100, 300);
        assertEquals(24, ring.size());
        double previous = 0;
        for (BlockPos p : ring) {
            double d = Math.sqrt(p.getX() * (double) p.getX() + p.getZ() * (double) p.getZ());
            assertTrue(d >= previous - 1.5, "rings must not go back inward: " + p);
            previous = d;
        }
    }

    @Test
    void the_first_ring_holds_the_compass_points_and_the_diagonals_at_the_step() {
        List<BlockPos> ring = SitingMath.ringCandidates(new BlockPos(1000, 64, -500), 100, 100);
        assertEquals(8, ring.size());
        assertTrue(ring.contains(new BlockPos(1000, 64, -600)));
        assertTrue(ring.contains(new BlockPos(1100, 64, -500)));
        assertTrue(ring.contains(new BlockPos(1000, 64, -400)));
        assertTrue(ring.contains(new BlockPos(900, 64, -500)));
        // Diagonals are 100 blocks away, not 100 on each axis.
        assertTrue(ring.contains(new BlockPos(1071, 64, -571)));
        assertTrue(ring.contains(new BlockPos(929, 64, -429)));
    }

    @Test
    void no_ring_reaches_past_the_limit_and_a_short_limit_gives_none() {
        for (BlockPos p : SitingMath.ringCandidates(BlockPos.ZERO, 100, 250)) {
            assertTrue(Math.sqrt(p.getX() * (double) p.getX() + p.getZ() * (double) p.getZ()) <= 250.5);
        }
        assertTrue(SitingMath.ringCandidates(BlockPos.ZERO, 100, 99).isEmpty());
    }

    @Test
    void a_chunks_center_takes_one_chunk_at_the_reach_of_a_check_and_of_a_pad() {
        BlockPos center = new BlockPos(3 * 16 + 8, 70, 5 * 16 + 8);
        assertEquals(List.of(new ChunkPos(3, 5)), SitingMath.chunksWithin(center, 5));
        assertEquals(List.of(new ChunkPos(3, 5)), SitingMath.chunksWithin(center, 7));
        assertEquals(9, SitingMath.chunksWithin(center, 11).size());
    }

    @Test
    void a_chunks_corner_takes_the_four_chunks_that_meet_there() {
        List<ChunkPos> chunks = SitingMath.chunksWithin(new BlockPos(3 * 16, 70, 5 * 16), 5);
        assertEquals(4, chunks.size());
        assertTrue(chunks.containsAll(List.of(
                new ChunkPos(2, 4), new ChunkPos(2, 5), new ChunkPos(3, 4), new ChunkPos(3, 5))), chunks::toString);
    }

    @Test
    void negative_coordinates_take_the_chunks_they_are_in() {
        assertEquals(List.of(new ChunkPos(-1, -2)), SitingMath.chunksWithin(new BlockPos(-8, 70, -24), 5));
        List<ChunkPos> chunks = SitingMath.chunksWithin(new BlockPos(-1, 70, -8), 5);
        assertEquals(List.of(new ChunkPos(-1, -1), new ChunkPos(0, -1)), chunks);
    }

    @Test
    void every_block_within_the_reach_is_in_a_chunk_on_the_list_and_every_chunk_has_one() {
        for (int reach : new int[]{5, 7, 11}) {
            for (int x = -20; x < 20; x++) {
                List<ChunkPos> chunks = SitingMath.chunksWithin(new BlockPos(x, 70, 8), reach);
                for (ChunkPos chunk : chunks) {
                    assertTrue(chunk.getMinBlockX() <= x + reach && chunk.getMaxBlockX() >= x - reach, x + " " + chunk);
                }
                for (int dx = -reach; dx <= reach; dx++) {
                    ChunkPos holding = new ChunkPos((x + dx) >> 4, 0);
                    assertTrue(chunks.contains(holding), x + " reach " + reach + " misses " + holding);
                }
            }
        }
    }

    @Test
    void a_disc_with_wood_land_stone_and_a_keeper_spot_passes() {
        SitingMath.Verdict v = SitingMath.judge(new SitingMath.Reading(5, 0.3, 10, true), NEED);
        assertTrue(v.passes());
        assertEquals(4.0, v.score(), 1e-9);
    }

    @Test
    void any_one_failing_requirement_fails_the_disc() {
        assertFalse(SitingMath.judge(new SitingMath.Reading(4, 0.0, 99, true), NEED).passes());
        assertFalse(SitingMath.judge(new SitingMath.Reading(9, 0.31, 99, true), NEED).passes());
        assertFalse(SitingMath.judge(new SitingMath.Reading(9, 0.0, 9, true), NEED).passes());
        assertFalse(SitingMath.judge(new SitingMath.Reading(9, 0.0, 99, false), NEED).passes());
    }

    @Test
    void a_failed_disc_scores_by_how_close_it_came() {
        double none = SitingMath.judge(new SitingMath.Reading(0, 1.0, 0, false), NEED).score();
        double close = SitingMath.judge(new SitingMath.Reading(4, 0.35, 9, true), NEED).score();
        assertTrue(close > none);
        assertTrue(close < 4.0);
    }

    @Test
    void a_zero_requirement_is_always_met() {
        SitingMath.Requirements lax = new SitingMath.Requirements(0, 1.0, 0);
        assertTrue(SitingMath.judge(new SitingMath.Reading(0, 1.0, 0, true), lax).passes());
    }

    @Test
    void untouched_ground_pays_nothing() {
        assertEquals(0.0, SitingMath.usedGroundPenalty(0, 12000, 0.5), 1e-9);
    }

    @Test
    void a_chunk_halfway_to_full_pays_half_the_maximum() {
        // Fractional on purpose: an integer division would give 0 here and 1 only from full ticks on.
        assertEquals(0.25, SitingMath.usedGroundPenalty(6000, 12000, 0.5), 1e-9);
    }

    @Test
    void a_chunk_at_or_past_full_pays_the_maximum_and_no_more() {
        assertEquals(0.5, SitingMath.usedGroundPenalty(12000, 12000, 0.5), 1e-9);
        assertEquals(0.5, SitingMath.usedGroundPenalty(3_600_000L, 12000, 0.5), 1e-9);
        assertEquals(0.9, SitingMath.usedGroundPenalty(Long.MAX_VALUE, 1, 0.9), 1e-9);
    }

    @Test
    void a_maximum_of_zero_turns_the_rule_off() {
        assertEquals(0.0, SitingMath.usedGroundPenalty(12000, 12000, 0.0), 1e-9);
    }
}
