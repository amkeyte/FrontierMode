package com.arryn.frontiermode.bosstell.common;

import com.arryn.frontiermode.bosstell.common.CompassLogic.RingNumbers;
import com.arryn.satchel.common.tunable.Tunable;

import java.util.List;

/**
 * The numbers Intuition's ring goes by. Accessor methods, not fields: a {@link Tunable} is constructed fresh at
 * point of use, so a changed number is read at the next search or level-up.
 */
// see wiki frontiermode/architecture/special-compass § Intuition's ring
public final class BossTellRules {

    private BossTellRules() {
    }

    /** All five numbers, as {@link CompassLogic#ringRadius} takes them. */
    public static RingNumbers ringNumbers() {
        return new RingNumbers(intuitionBlocksPerLevel(), List.of(
                intuitionSecondStep(), intuitionThirdStep(), intuitionFourthStep(), intuitionFifthStep()));
    }

    /** Blocks for each of the Keeper's levels that the closest ring is wide, where half the Border's radius is more. */
    public static int intuitionBlocksPerLevel() {
        return new Tunable("intuitionBlocksPerLevel", 1, 100, 10).intValue();
    }

    /** The share of the distance from the Border's full radius to the closest ring that the second enchant takes off. */
    public static double intuitionSecondStep() {
        return new Tunable("intuitionSecondStep", 0f, 1f, 0.4f).floatValue();
    }

    /** The share that the third enchant takes off. */
    public static double intuitionThirdStep() {
        return new Tunable("intuitionThirdStep", 0f, 1f, 0.3f).floatValue();
    }

    /** The share that the fourth enchant takes off. */
    public static double intuitionFourthStep() {
        return new Tunable("intuitionFourthStep", 0f, 1f, 0.2f).floatValue();
    }

    /** The share that the fifth enchant takes off. */
    public static double intuitionFifthStep() {
        return new Tunable("intuitionFifthStep", 0f, 1f, 0.1f).floatValue();
    }
}
