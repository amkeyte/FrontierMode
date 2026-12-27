package test.arryn.frontiermode.feral.common;

import com.arryn.frontiermode.feral.common.FeralLogic;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The area a player's pack is counted in and spawned in, and how far up or down. */
// see wiki frontiermode/architecture/feral/spawning § Who gets a pack
class FeralLogicTest {

    private static final int RADIUS = 64;
    private static final BlockPos PLAYER = new BlockPos(-1650, 130, -1120);
    private static final AABB AREA = FeralLogic.packArea(PLAYER, RADIUS);

    @Test
    void a_spot_as_far_below_the_player_as_the_radius_is_in_and_a_block_farther_is_not() {
        assertTrue(FeralLogic.isInPackArea(AREA, PLAYER.below(RADIUS)));
        assertFalse(FeralLogic.isInPackArea(AREA, PLAYER.below(RADIUS + 1)));
    }

    @Test
    void the_area_reaches_the_radius_on_every_axis_and_no_farther() {
        int[][] axes = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        for (int[] a : axes) {
            BlockPos edge = PLAYER.offset(a[0] * RADIUS, a[1] * RADIUS, a[2] * RADIUS);
            BlockPos past = edge.offset(a[0], a[1], a[2]);
            assertTrue(FeralLogic.isInPackArea(AREA, edge), "in: " + edge);
            assertFalse(FeralLogic.isInPackArea(AREA, past), "out: " + past);
        }
    }

    @Test
    void a_spot_sixteen_blocks_up_or_down_is_near_and_seventeen_is_not_however_far_off_it_is_across() {
        for (int across : new int[]{0, 10, 45, 300}) {
            BlockPos level = PLAYER.offset(across, 0, -across);
            assertTrue(FeralLogic.isNearInHeight(PLAYER, level, 16), "across " + across);
            assertTrue(FeralLogic.isNearInHeight(PLAYER, level.above(16), 16), "across " + across);
            assertTrue(FeralLogic.isNearInHeight(PLAYER, level.below(16), 16), "across " + across);
            assertFalse(FeralLogic.isNearInHeight(PLAYER, level.above(17), 16), "across " + across);
            assertFalse(FeralLogic.isNearInHeight(PLAYER, level.below(17), 16), "across " + across);
        }
    }

    @Test
    void a_member_made_on_any_accepted_spot_is_counted() {
        // Upkeep counts a mob whose body touches the area. A zombie is 0.6 wide and 1.95 high.
        for (int dy = -RADIUS - 3; dy <= RADIUS + 3; dy++) {
            for (int dx = -RADIUS - 3; dx <= RADIUS + 3; dx++) {
                BlockPos spot = PLAYER.offset(dx, dy, 0);
                double x = spot.getX() + 0.5;
                double z = spot.getZ() + 0.5;
                AABB body = new AABB(x - 0.3, spot.getY(), z - 0.3, x + 0.3, spot.getY() + 1.95, z + 0.3);
                if (FeralLogic.isInPackArea(AREA, spot)) {
                    assertTrue(AREA.intersects(body), "made but not counted: " + spot);
                }
            }
        }
    }
}
