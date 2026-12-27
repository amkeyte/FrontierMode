package test.arryn.frontiermode.border.common;

import com.arryn.frontiermode.border.common.BorderCurveMath;
import com.arryn.frontiermode.border.common.fixture.Shape;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The three curve shapes: each is at its most at the Border's center and nothing at the edge, and bends its own way in
 * between.
 */
// see wiki frontiermode/architecture/border-curve § Evaluation: BorderMath, not a service class
class BorderCurveMathTest {

    private static final double DELTA = 1e-9;

    @Test
    void linear_is_max_at_center_and_zero_at_the_edge() {
        assertEquals(1.0, BorderCurveMath.intensityAt(Shape.LINEAR, 1.0, 0.0), DELTA);
        assertEquals(0.0, BorderCurveMath.intensityAt(Shape.LINEAR, 1.0, 1.0), DELTA);
        assertEquals(0.5, BorderCurveMath.intensityAt(Shape.LINEAR, 1.0, 0.5), DELTA);
    }

    @Test
    void square_is_max_at_center_and_zero_at_the_edge() {
        assertEquals(1.0, BorderCurveMath.intensityAt(Shape.SQUARE, 1.0, 0.0), DELTA);
        assertEquals(0.0, BorderCurveMath.intensityAt(Shape.SQUARE, 1.0, 1.0), DELTA);
        // SQUARE stays high longer and drops late, so it is above LINEAR at the same halfway distance.
        assertTrue(BorderCurveMath.intensityAt(Shape.SQUARE, 1.0, 0.5)
                > BorderCurveMath.intensityAt(Shape.LINEAR, 1.0, 0.5));
    }

    @Test
    void log_is_max_at_center_and_zero_at_the_edge() {
        assertEquals(1.0, BorderCurveMath.intensityAt(Shape.LOG, 2.0, 0.0), DELTA);
        assertEquals(0.0, BorderCurveMath.intensityAt(Shape.LOG, 2.0, 1.0), DELTA);
    }

    @Test
    void log_spikes_close_to_center_then_flattens_toward_the_edge() {
        // LOG is steep near the center and flattens toward the edge: from 0 to 0.1 it drops more than from 0.9 to 1.0.
        double steepness = 5.0;
        double dropNearCenter = BorderCurveMath.intensityAt(Shape.LOG, steepness, 0.0)
                - BorderCurveMath.intensityAt(Shape.LOG, steepness, 0.1);
        double dropNearEdge = BorderCurveMath.intensityAt(Shape.LOG, steepness, 0.9)
                - BorderCurveMath.intensityAt(Shape.LOG, steepness, 1.0);

        assertTrue(dropNearCenter > dropNearEdge);
    }

    @Test
    void normalized_distance_beyond_the_edge_reads_as_the_edge() {
        assertEquals(
                BorderCurveMath.intensityAt(Shape.LINEAR, 1.0, 1.0),
                BorderCurveMath.intensityAt(Shape.LINEAR, 1.0, 5.0),
                DELTA
        );
    }
}
