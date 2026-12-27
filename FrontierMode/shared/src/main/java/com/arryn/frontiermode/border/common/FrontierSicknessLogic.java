package com.arryn.frontiermode.border.common;

/**
 * The math of Frontier Sickness's severity climb, the ambient unease and Sick Wildlife's spawn density, free of
 * Minecraft types. Its numbers are {@link BorderConstants}'.
 */
public final class FrontierSicknessLogic {

    private FrontierSicknessLogic() {}

    // Severity (design/wilds.md § Frontier Sickness): the distance sets how bad it is trying to get, and the
    // player's condition climbs toward that the longer they stay.

    /**
     * The severity a player {@code frontierDistance} blocks past the Frontier is heading for. No
     * ceiling. Linear in distance, scaled by {@code targetScale} (see
     * {@code BorderConstants.SICKNESS_TARGET_SCALE}).
     */
    public static double severityTarget(int frontierDistance, double targetScale) {
        if (frontierDistance <= 0) {
            return 0.0;
        }
        return frontierDistance * targetScale;
    }

    /**
     * One tick's worth of catch-up toward {@code target} from {@code previousSeverity} --
     * exponential approach, {@code climbRate} in {@code (0, 1]} (the fraction of the remaining gap
     * closed per tick). A rate of 0 would never move and a rate of 1 would snap, so callers keep it
     * between the two.
     *
     * <p>Symmetric in both directions -- this same formula carries severity back down toward 0
     * once {@code target} is 0 again (player back inside the Frontier). Never negative: floored
     * at 0 rather than letting floating-point overshoot on the final tick of a decay produce a
     * small negative severity.
     */
    public static double climbSeverity(double previousSeverity, double target, double climbRate) {
        double next = previousSeverity + (target - previousSeverity) * climbRate;
        return Math.max(0.0, next);
    }

    // Sick Wildlife's density multiplier: a fast rise right at the Frontier edge, flattening to a fixed multiplier
    // further out, unlike the severity above and Feral's own scaling, which have no ceiling.

    /**
     * Spawn-density multiplier for a passive mob spawning {@code frontierDistance} blocks past
     * the Frontier -- {@code 1.0} at the edge itself, rising quickly (per {@code falloffDistance},
     * the distance at which it's already ~63% of the way to {@code maxMultiplier}) and flattening
     * out at {@code maxMultiplier} well before any real distance -- deliberately not a slow,
     * continuous climb the way {@link #severityTarget} is. {@code frontierDistance <= 0} (not in
     * the Wilds at all) always returns {@code 1.0} -- no boost.
     */
    public static double wildlifeDensityMultiplier(int frontierDistance, double falloffDistance, double maxMultiplier) {
        if (frontierDistance <= 0 || falloffDistance <= 0.0) {
            return 1.0;
        }
        double rise = 1.0 - Math.exp(-frontierDistance / falloffDistance);
        return 1.0 + (maxMultiplier - 1.0) * rise;
    }

    // ------------------------------------------------------------------
    // Ambient unease (wiki wilds.md § Ambient unease): how likely a clip is, and how loud, by the sickness.
    // ------------------------------------------------------------------

    /** The chance that one roll plays a clip, from the least with no sickness to the most where it starts to hurt. */
    public static double uneaseChance(double severity) {
        return byIntensity(severity, BorderConstants.WILDS_UNEASE_CHANCE_MIN, BorderConstants.WILDS_UNEASE_CHANCE_MAX);
    }

    /** The volume a clip plays at, on the same scale as {@link #uneaseChance}. */
    public static double uneaseVolume(double severity) {
        return byIntensity(severity, BorderConstants.WILDS_UNEASE_VOLUME_MIN, BorderConstants.WILDS_UNEASE_VOLUME_MAX);
    }

    // Linear in the intensity: severity over the severity the damage tier starts at, held between 0 and 1.
    private static double byIntensity(double severity, double least, double most) {
        double intensity = severity / BorderConstants.SICKNESS_TIER_4_BLINDNESS_DAMAGE_NAUSEA;
        return least + (most - least) * Math.max(0.0, Math.min(1.0, intensity));
    }
}
