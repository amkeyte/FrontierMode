package test.arryn.frontiermode.border.common;

import com.arryn.frontiermode.border.common.BorderConstants;
import com.arryn.frontiermode.border.common.FrontierSicknessLogic;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Frontier Sickness's severity climb, Sick Wildlife's density multiplier, and the chance and volume of the Wilds'
 * ambient unease.
 */
// see wiki frontiermode/architecture/wilds § Consumers: Frontier Sickness, Sick Wildlife, and Feral, § Ambient unease
class FrontierSicknessLogicTest {

    private static final double DELTA = 1e-9;

    @Test
    void severityTarget_is_zero_when_not_in_the_wilds() {
        assertEquals(0.0, FrontierSicknessLogic.severityTarget(0, 1.0), DELTA);
    }

    @Test
    void severityTarget_scales_linearly_with_distance() {
        assertEquals(50.0, FrontierSicknessLogic.severityTarget(100, 0.5), DELTA);
    }

    @Test
    void climbSeverity_moves_toward_the_target_without_snapping() {
        double next = FrontierSicknessLogic.climbSeverity(0.0, 100.0, 0.1);
        assertEquals(10.0, next, DELTA);
        assertTrue(next < 100.0, "one tick of catch-up should not reach the target outright");
    }

    @Test
    void climbSeverity_approaches_the_target_over_repeated_ticks() {
        double severity = 0.0;
        for (int i = 0; i < 200; i++) {
            severity = FrontierSicknessLogic.climbSeverity(severity, 100.0, 0.1);
        }
        assertEquals(100.0, severity, 1e-6);
    }

    @Test
    void climbSeverity_is_symmetric_and_decays_back_toward_a_lower_target() {
        double severity = FrontierSicknessLogic.climbSeverity(100.0, 0.0, 0.1);
        assertEquals(90.0, severity, DELTA);
    }

    @Test
    void climbSeverity_never_goes_negative() {
        assertEquals(0.0, FrontierSicknessLogic.climbSeverity(0.05, 0.0, 1.0), DELTA);
    }

    @Test
    void wildlifeDensityMultiplier_is_flat_outside_the_wilds() {
        assertEquals(1.0, FrontierSicknessLogic.wildlifeDensityMultiplier(0, 10.0, 2.0), DELTA);
    }

    @Test
    void wildlifeDensityMultiplier_rises_quickly_near_the_frontier_edge() {
        // One falloff distance out, the rise term (1 - e^-1) is already about 63% of the way from 1.0 to the most: the
        // change is felt right at the edge.
        double atOneFalloff = FrontierSicknessLogic.wildlifeDensityMultiplier(10, 10.0, 2.0);
        assertEquals(1.0 + (1.0 - Math.exp(-1.0)), atOneFalloff, DELTA);
        assertTrue(atOneFalloff > 1.5, "should already be well past halfway to the flat multiplier one falloff-distance out");
    }

    @Test
    void wildlifeDensityMultiplier_flattens_toward_the_max_multiplier_far_out() {
        double farOut = FrontierSicknessLogic.wildlifeDensityMultiplier(10_000, 10.0, 2.0);
        assertEquals(2.0, farOut, 1e-6);
    }

    @Test
    void unease_runs_from_its_least_with_no_sickness_to_its_most_at_the_damage_tier() {
        double full = BorderConstants.SICKNESS_TIER_4_BLINDNESS_DAMAGE_NAUSEA;
        assertEquals(BorderConstants.WILDS_UNEASE_CHANCE_MIN, FrontierSicknessLogic.uneaseChance(0.0), DELTA);
        assertEquals(BorderConstants.WILDS_UNEASE_CHANCE_MAX, FrontierSicknessLogic.uneaseChance(full), DELTA);
        assertEquals(BorderConstants.WILDS_UNEASE_VOLUME_MIN, FrontierSicknessLogic.uneaseVolume(0.0), DELTA);
        assertEquals(BorderConstants.WILDS_UNEASE_VOLUME_MAX, FrontierSicknessLogic.uneaseVolume(full), DELTA);
    }

    @Test
    void unease_climbs_in_a_straight_line_and_stops_at_its_most() {
        double full = BorderConstants.SICKNESS_TIER_4_BLINDNESS_DAMAGE_NAUSEA;
        double middle = (BorderConstants.WILDS_UNEASE_CHANCE_MIN + BorderConstants.WILDS_UNEASE_CHANCE_MAX) / 2;
        assertEquals(middle, FrontierSicknessLogic.uneaseChance(full / 2), DELTA);
        assertEquals(BorderConstants.WILDS_UNEASE_CHANCE_MAX, FrontierSicknessLogic.uneaseChance(full * 5), DELTA);
        assertEquals(BorderConstants.WILDS_UNEASE_VOLUME_MAX, FrontierSicknessLogic.uneaseVolume(full * 5), DELTA);
    }
}
