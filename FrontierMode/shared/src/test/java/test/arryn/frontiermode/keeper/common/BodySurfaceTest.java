package test.arryn.frontiermode.keeper.common;

import com.arryn.frontiermode.keeper.common.BodySurface;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A body's surface is the area of its box's four sides and top. */
// see wiki frontiermode/architecture/keeper/defeat § The fall: burst and chime,
//     wiki frontiermode/architecture/keeper/code-map § Client-side eyes and flash
class BodySurfaceTest {

    private static AABB box(double x, double y, double z) {
        return new AABB(10, 64, -3, 10 + x, 64 + y, -3 + z);
    }

    @Test
    void a_unit_cube_has_four_sides_and_a_top() {
        assertEquals(5.0, BodySurface.of(box(1, 1, 1)), 1e-9);
    }

    @Test
    void a_zombie_sized_box_is_about_five_square_blocks() {
        // 0.6 wide and deep, 1.95 tall: 2 x 1.2 x 1.95 + 0.36
        assertEquals(5.04, BodySurface.of(box(0.6, 1.95, 0.6)), 1e-9);
    }

    @Test
    void a_box_with_different_sides_counts_each_pair_once() {
        // 2 x (3 + 5) x 4 + 3 x 5
        assertEquals(79.0, BodySurface.of(box(3, 4, 5)), 1e-9);
    }

    @Test
    void where_the_box_sits_does_not_matter() {
        assertEquals(BodySurface.of(new AABB(0, 0, 0, 2, 3, 4)), BodySurface.of(new AABB(-100, 70, 55, -98, 73, 59)), 1e-9);
    }

    @Test
    void a_body_two_point_three_times_as_big_has_more_than_five_times_the_surface() {
        double small = BodySurface.of(box(0.6, 1.95, 0.6));
        double big = BodySurface.of(box(0.6 * 2.3, 1.95 * 2.3, 0.6 * 2.3));
        assertTrue(big > 5 * small, "small " + small + ", big " + big);
    }
}
