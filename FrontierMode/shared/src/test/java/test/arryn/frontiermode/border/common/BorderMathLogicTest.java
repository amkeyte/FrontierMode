package test.arryn.frontiermode.border.common;

import com.arryn.frontiermode.border.common.BorderMathLogic;
import com.arryn.frontiermode.border.common.BorderMathLogic.Disc;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The X/Z geometry: the distance and direction between two points, the distance to a Border's edge, and whether the
 * Frontier line is within reach.
 */
class BorderMathLogicTest {

    private static final double DELTA = 1e-9;

    @Test
    void distanceTo_is_zero_for_coincident_points() {
        assertEquals(0.0, BorderMathLogic.distanceTo(5, 5, 5, 5), DELTA);
    }

    @Test
    void distanceTo_matches_a_real_3_4_5_pair() {
        // (0,0) -> (3,4): classic 3-4-5 right triangle, exact in double precision.
        assertEquals(5.0, BorderMathLogic.distanceTo(0, 0, 3, 4), DELTA);
    }

    @Test
    void distanceTo_ignores_direction_travelled() {
        assertEquals(
                BorderMathLogic.distanceTo(0, 0, 3, 4),
                BorderMathLogic.distanceTo(3, 4, 0, 0),
                DELTA
        );
    }

    @Test
    void direction_is_zero_vector_for_coincident_points() {
        assertArrayEquals(new double[] {0.0, 0.0}, BorderMathLogic.direction(7, -2, 7, -2), DELTA);
    }

    @Test
    void direction_is_a_unit_vector_toward_the_target() {
        // (0,0) -> (3,4): same 3-4-5 pair, normalized.
        assertArrayEquals(new double[] {0.6, 0.8}, BorderMathLogic.direction(0, 0, 3, 4), DELTA);
    }

    @Test
    void direction_along_a_single_axis_is_the_unit_axis_vector() {
        assertArrayEquals(new double[] {1.0, 0.0}, BorderMathLogic.direction(0, 0, 10, 0), DELTA);
        assertArrayEquals(new double[] {0.0, -1.0}, BorderMathLogic.direction(0, 0, 0, -10), DELTA);
    }

    // ------------------------------------------------------------------
    // distanceToEdge: a plain length, positive outside the circle and negative inside. The (100, 0) point against a
    // radius of 40 catches a squared distance used by mistake, which would give 100 * 100 - 40 and not 60.
    // ------------------------------------------------------------------

    @Test
    void distanceToEdge_is_zero_exactly_on_the_edge() {
        assertEquals(0.0, BorderMathLogic.distanceToEdge(40.0, 40), DELTA);
    }

    @Test
    void distanceToEdge_is_negative_inside_the_circle() {
        assertEquals(-15.0, BorderMathLogic.distanceToEdge(25.0, 40), DELTA);
    }

    @Test
    void distanceToEdge_is_positive_outside_the_circle_and_matches_the_real_pre_bugfix_regression_case() {
        // (100, 0) against a radius of 40 around (0, 0): 100 - 40.
        assertEquals(60.0, BorderMathLogic.distanceToEdge(100.0, 40), DELTA);
    }

    @Test
    void distanceToEdge_at_the_center_is_the_negative_radius() {
        assertEquals(-40.0, BorderMathLogic.distanceToEdge(0.0, 40), DELTA);
    }

    // ------------------------------------------------------------------
    // lineWithin: the Frontier line within reach, from either side of it.
    // see wiki frontiermode/architecture/wilds § Near the Frontier line
    // ------------------------------------------------------------------

    private static final List<Disc> ONE = List.of(new Disc(0, 0, 100));

    /** Two Borders whose edges cross at (50, +-86.6). */
    private static final List<Disc> TWO = List.of(new Disc(0, 0, 100), new Disc(100, 0, 100));

    @Test
    void lineWithin_inside_one_border_reaches_exactly_as_far_as_reach() {
        assertTrue(BorderMathLogic.lineWithin(ONE, 90, 0, 10));
        assertFalse(BorderMathLogic.lineWithin(ONE, 89, 0, 10));
    }

    @Test
    void lineWithin_outside_one_border_reaches_exactly_as_far_as_reach() {
        assertTrue(BorderMathLogic.lineWithin(ONE, 110, 0, 10));
        assertFalse(BorderMathLogic.lineWithin(ONE, 111, 0, 10));
    }

    @Test
    void lineWithin_ignores_an_edge_another_border_covers() {
        // 3 blocks from the first Border's edge, deep inside the second.
        assertFalse(BorderMathLogic.lineWithin(TWO, 97, 0, 10));
    }

    @Test
    void lineWithin_finds_where_two_edges_cross() {
        // Each edge's nearest point from here is covered by the other Border; the crossing is 6.6 away.
        assertTrue(BorderMathLogic.lineWithin(TWO, 50, 80, 10));
        assertFalse(BorderMathLogic.lineWithin(TWO, 50, 70, 10));
    }

    @Test
    void lineWithin_counts_the_edge_of_a_pocket_the_borders_enclose() {
        List<Disc> ring = List.of(new Disc(0, 0, 55), new Disc(100, 0, 55), new Disc(50, 87, 55));
        assertTrue(BorderMathLogic.lineWithin(ring, 50, 29, 3));
        assertFalse(BorderMathLogic.lineWithin(ring, 50, 29, 2));
    }

    @Test
    void lineWithin_answers_from_the_centre_of_a_border_no_wider_than_reach() {
        assertTrue(BorderMathLogic.lineWithin(List.of(new Disc(0, 0, 8)), 0, 0, 10));
    }

    @Test
    void lineWithin_is_false_with_no_borders() {
        assertFalse(BorderMathLogic.lineWithin(List.of(), 0, 0, 10));
    }
}
