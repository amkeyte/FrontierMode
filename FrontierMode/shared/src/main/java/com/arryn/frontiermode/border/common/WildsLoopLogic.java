package com.arryn.frontiermode.border.common;

/**
 * The volume math of the low loop, free of Minecraft types so it can be unit tested: the swell every loop is scaled by,
 * the step toward it, and the even way down once the player is back inside.
 */
// see wiki frontiermode/architecture/wilds § The low loop
public final class WildsLoopLogic {

    // A falling swell this small is silence: sixty even steps need not land on exactly 0.
    private static final double SILENT = 1e-9;

    private WildsLoopLogic() {
    }

    /** The swell a player {@code distance} blocks past the Frontier, above 0, is heading for. */
    public static double swellTarget(int distance) {
        double reach = Math.min(1.0, distance / BorderConstants.WILDS_LOOP_FULL_DISTANCE);
        return BorderConstants.WILDS_LOOP_FLOOR + (1.0 - BorderConstants.WILDS_LOOP_FLOOR) * reach;
    }

    /** {@code current} moved toward {@code target} by at most one tick's fade step. */
    public static double approach(double current, double target) {
        double step = 1.0 / BorderConstants.WILDS_LOOP_FADE_TICKS;
        if (Math.abs(target - current) <= step) {
            return target;
        }
        return current + Math.signum(target - current) * step;
    }

    /** The step that takes a swell of {@code from} to 0 in the ticks of the way home. */
    public static double homeStep(double from) {
        return from / BorderConstants.WILDS_LOOP_HOME_TICKS;
    }

    /** One tick back inside: {@code swell} less {@code step}, 0 once nothing is left. */
    public static double stepHome(double swell, double step) {
        double next = swell - step;
        return next > SILENT ? next : 0.0;
    }
}
