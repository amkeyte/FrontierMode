package test.arryn.frontiermode.border.common;

import com.arryn.frontiermode.border.common.BorderConstants;
import com.arryn.frontiermode.border.common.WildsLoopLogic;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The low loop's volume math. */
// see wiki frontiermode/architecture/wilds § The low loop
class WildsLoopLogicTest {

    private static final double DELTA = 1e-9;

    @Test
    void swellTarget_starts_at_the_floor_and_is_full_at_the_full_distance() {
        int full = (int) BorderConstants.WILDS_LOOP_FULL_DISTANCE;
        assertTrue(WildsLoopLogic.swellTarget(1) > BorderConstants.WILDS_LOOP_FLOOR);
        assertEquals(1.0, WildsLoopLogic.swellTarget(full), DELTA);
        assertEquals(1.0, WildsLoopLogic.swellTarget(full * 5), DELTA);
    }

    @Test
    void approach_moves_one_step_and_lands_on_the_target() {
        double step = 1.0 / BorderConstants.WILDS_LOOP_FADE_TICKS;
        assertEquals(step, WildsLoopLogic.approach(0.0, 1.0), DELTA);
        assertEquals(1.0 - step, WildsLoopLogic.approach(1.0, 0.0), DELTA);
        assertEquals(0.5, WildsLoopLogic.approach(0.5 + step / 2, 0.5), 0.0);
    }

    @Test
    void the_way_home_reaches_silence_in_its_ticks_from_any_swell() {
        double swell = 0.7;
        double step = WildsLoopLogic.homeStep(swell);
        for (int tick = 1; tick < BorderConstants.WILDS_LOOP_HOME_TICKS; tick++) {
            swell = WildsLoopLogic.stepHome(swell, step);
            assertTrue(swell > 0.0);
        }
        assertEquals(0.0, WildsLoopLogic.stepHome(swell, step), 0.0);
    }
}
