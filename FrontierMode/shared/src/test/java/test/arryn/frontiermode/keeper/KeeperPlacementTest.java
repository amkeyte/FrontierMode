package test.arryn.frontiermode.keeper;

import com.arryn.frontiermode.keeper.KeeperPlacement;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A spot is moved to its chunk's center only where that stays in the Keeper's ring. */
// see wiki frontiermode/architecture/keeper/creation § Placement
class KeeperPlacementTest {

    private static double distance(BlockPos a, BlockPos b) {
        return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
    }

    @Test
    void a_spot_with_room_around_it_goes_to_its_chunks_center() {
        BlockPos center = new BlockPos(0, 64, 0);
        assertEquals(new BlockPos(200, 64, 8),
                KeeperPlacement.snapped(new BlockPos(193, 64, 15), center, 150, 225));
        assertEquals(new BlockPos(-200, 64, -8),
                KeeperPlacement.snapped(new BlockPos(-193, 64, -1), center, 150, 225));
    }

    @Test
    void a_snap_onto_the_borders_own_center_is_not_made() {
        // A Border centered on a chunk's center, as one grown from a snapped Keeper is, with a ring close around it.
        BlockPos center = new BlockPos(8, 64, 8);
        BlockPos sample = new BlockPos(14, 64, 8);
        assertEquals(sample, KeeperPlacement.snapped(sample, center, 6, 9));
    }

    @Test
    void a_snap_past_the_far_edge_is_not_made() {
        BlockPos center = new BlockPos(0, 64, 0);
        BlockPos sample = new BlockPos(16, 64, 0);
        assertEquals(sample, KeeperPlacement.snapped(sample, center, 10, 20));
    }

    @Test
    void a_moved_spot_is_always_in_the_ring_and_one_outside_it_is_always_the_sample() {
        for (int inner = 0; inner <= 60; inner += 6) {
            int outer = inner * 3 / 2;
            for (int cx = -9; cx <= 9; cx += 3) {
                BlockPos center = new BlockPos(cx, 64, -cx);
                for (int degree = 0; degree < 360; degree += 5) {
                    double angle = Math.toRadians(degree);
                    BlockPos sample = center.offset((int) (Math.cos(angle) * outer), 0, (int) (Math.sin(angle) * outer));
                    BlockPos spot = KeeperPlacement.snapped(sample, center, inner, outer);
                    if (!spot.equals(sample)) {
                        assertEquals(8, Math.floorMod(spot.getX(), 16));
                        assertEquals(8, Math.floorMod(spot.getZ(), 16));
                        assertTrue(distance(spot, center) >= inner && distance(spot, center) <= outer, spot + " " + center);
                    }
                }
            }
        }
    }
}
