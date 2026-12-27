package test.arryn.frontiermode.structure.common;

import com.arryn.frontiermode.structure.common.CairnPlacement;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.OptionalInt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How many Cairns a boss gets, and where they may go. */
// see wiki frontiermode/architecture/cairn § Data model, § Placement
class CairnPlacementTest {

    private static int countAt(int pathPosition) {
        return CairnPlacement.count(OptionalInt.of(pathPosition));
    }

    @Test
    void no_cairn_before_path_position_twenty() {
        for (int p : new int[]{1, 5, 14, 15, 19}) {
            assertEquals(0, countAt(p), "position " + p);
        }
    }

    @Test
    void one_cairn_at_twenty_and_one_more_on_each_milestone() {
        assertEquals(1, countAt(20));
        assertEquals(1, countAt(24));
        assertEquals(2, countAt(25));
        assertEquals(2, countAt(29));
        assertEquals(3, countAt(30));
        assertEquals(17, countAt(100));
    }

    @Test
    void every_block_of_a_chunk_is_moved_five_to_ten_in_and_five_away_at_most() {
        for (int chunk : new int[]{0, 7, -1, -30}) {
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    BlockPos from = new BlockPos(chunk * 16 + x, 64, chunk * 16 + z);
                    BlockPos to = CairnPlacement.intoChunk(from);
                    for (int[] axis : new int[][]{{from.getX(), to.getX()}, {from.getZ(), to.getZ()}}) {
                        int in = axis[1] - chunk * 16;
                        assertTrue(in >= 5 && in <= 10, from + " -> " + to);
                        assertTrue(Math.abs(axis[1] - axis[0]) <= 5, from + " -> " + to);
                    }
                    assertEquals(from.getY(), to.getY());
                }
            }
        }
    }

    @Test
    void a_candidate_far_enough_in_already_stays_where_it_is() {
        for (int in = 5; in <= 10; in++) {
            BlockPos candidate = new BlockPos(-32 + in, 64, 48 + in);
            assertEquals(candidate, CairnPlacement.intoChunk(candidate));
        }
    }

    @Test
    void a_boss_with_no_path_position_gets_none() {
        assertEquals(0, CairnPlacement.count(OptionalInt.empty()));
    }

    @Test
    void the_band_is_half_to_all_of_the_home_borders_radius() {
        assertEquals(4, CairnPlacement.innerRadius(8));
        assertEquals(8, CairnPlacement.outerRadius(8));
        assertEquals(100, CairnPlacement.innerRadius(200));
        assertEquals(200, CairnPlacement.outerRadius(200));
    }

    @Test
    void the_band_never_inverts_even_on_a_tiny_border() {
        for (int radius = 1; radius <= 64; radius++) {
            assertTrue(CairnPlacement.innerRadius(radius) <= CairnPlacement.outerRadius(radius), "radius " + radius);
        }
    }
}
