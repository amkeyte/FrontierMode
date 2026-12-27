package com.arryn.frontiermode.difficulty.common;

import com.arryn.satchel.common.tunable.Tunable;

/**
 * The stat ladder's numbers, each built on a Tunable at each read, and the reference hit of the armor
 * read. Health and damage use the same {@code 1 + growth x (n - 1)} shape with separate growth factors,
 * so they can be tuned apart.
 */
// see wiki frontiermode/architecture/difficulty § Module shape
public final class DifficultyRules {

    private DifficultyRules() {
    }

    /** Growth per Difficulty for ordinary hostiles; every other rung adds to it. */
    public static double ordinaryHealthGrowth() {
        return new Tunable("ordinaryHealthGrowth", 0f, 1f, 0.075f).floatValue();
    }

    public static double ordinaryDamageGrowth() {
        return new Tunable("ordinaryDamageGrowth", 0f, 1f, 0.075f).floatValue();
    }

    /** A Sentinel's extra growth at the edge of the Sentinel zone (difficulty intensity 0). */
    public static double sentinelHealthGrowthFar() {
        return new Tunable("sentinelHealthGrowthFar", 0f, 1f, 0.01f).floatValue();
    }

    /** A Sentinel's extra growth beside the boss (difficulty intensity 1). */
    public static double sentinelHealthGrowthNear() {
        return new Tunable("sentinelHealthGrowthNear", 0f, 1f, 0.1f).floatValue();
    }

    public static double sentinelDamageGrowthFar() {
        return new Tunable("sentinelDamageGrowthFar", 0f, 1f, 0.01f).floatValue();
    }

    public static double sentinelDamageGrowthNear() {
        return new Tunable("sentinelDamageGrowthNear", 0f, 1f, 0.1f).floatValue();
    }

    /** A Feral mob's growth per path position. */
    // see wiki frontiermode/architecture/difficulty § The stat ladder
    public static double feralHealthGrowth() {
        return new Tunable("feralHealthGrowth", 0f, 1f, 0.075f).floatValue();
    }

    public static double feralDamageGrowth() {
        return new Tunable("feralDamageGrowth", 0f, 1f, 0.075f).floatValue();
    }

    /** A Keeper's extra growth per path position, on top of the ordinary growth. */
    public static double keeperHealthGrowth() {
        return new Tunable("keeperHealthGrowth", 0f, 2f, 0.31f).floatValue();
    }

    public static double keeperDamageGrowth() {
        return new Tunable("keeperDamageGrowth", 0f, 2f, 0.31f).floatValue();
    }

    /** Damage per hit of a vex an Evoker Keeper summons. Its health and size are vanilla's. */
    public static double keeperVexDamage() {
        return new Tunable("keeperVexDamage", 0f, 100f, 12f).floatValue();
    }

    /**
     * The damage one ordinary vex hit deals on Normal, the reference {@link DifficultyRules#keeperVexDamage} is
     * scaled from.
     */
    public static double vexReferenceHit() {
        // A vex's sword hit on Normal.
        return 9.0;
    }

    /**
     * The size, in points, of the hit the armor read runs vanilla's two reductions on; a larger hit makes armor
     * toughness count for more.
     */
    // see wiki frontiermode/architecture/difficulty § Armor answers back
    public static double armorReferenceHit() {
        return new Tunable("armorReferenceHit", 1f, 100f, 10f).floatValue();
    }
}
