package com.arryn.frontiermode.diorite.common;

import com.arryn.satchel.common.tunable.Tunable;

/**
 * The diorite module's numbers: the Diorite Striker's, the Edge Stone's, tree sap's and the Frontier lantern's. Each is
 * a {@link Tunable} built at the read.
 */
// see wiki frontiermode/architecture/diorite-tools
public final class DioriteRules {

    private DioriteRules() {
    }

    /** The chance that stripping a block with an axe pops one tree sap. */
    public static float treeSapChance() {
        return new Tunable("treeSapChance", 0f, 1f, 0.1f).floatValue();
    }

    /** Size of each spark's dust particle. */
    public static float strikerSparkSize() {
        return new Tunable("strikerSparkSize", 0.25f, 4f, 2.0f).floatValue();
    }

    /** Radius (blocks) of the circle the sparks sit on, in the plane of the struck face. */
    public static float strikerCircleRadius() {
        return new Tunable("strikerCircleRadius", 0.05f, 2f, 0.35f).floatValue();
    }

    /** The fewest sparks a colored strike throws; the count is picked at random each strike and carries no reading. */
    public static int strikerSparksMin() {
        return new Tunable("strikerSparksMin", 1, 10, 3).intValue();
    }

    /** The most sparks a colored strike throws. */
    public static int strikerSparksMax() {
        return new Tunable("strikerSparksMax", 1, 10, 5).intValue();
    }

    /** Ticks between one spark and the next, so the ring is watched round the dial; 0 fires them all together. */
    public static int strikerSparkDelayTicks() {
        return new Tunable("strikerSparkDelayTicks", 0, 20, 1).intValue();
    }

    /** Power of the explosion a strike makes off the Overworld. */
    public static float strikerBlastPower() {
        return new Tunable("strikerBlastPower", 0.1f, 4f, 1.0f).floatValue();
    }

    /** Durability a strike costs off the Overworld, instead of 1. */
    public static int strikerBlastDurability() {
        return new Tunable("strikerBlastDurability", 1, 64, 16).intValue();
    }

    /** How near (blocks) the Frontier line must pass a Frontier lantern, on either side, to light it. */
    public static int frontierLanternReach() {
        return new Tunable("frontierLanternReach", 1, 64, 10).intValue();
    }

    /** Gain of the Edge Stone's poof sound. */
    // see wiki frontiermode/architecture/effects § Sound gain
    public static float edgeStoneGain() {
        return new Tunable("edgeStoneGain", 0f, 4f, 1.0f).floatValue();
    }

    /** White poof particles an Edge Stone makes where it crosses the Frontier line. */
    public static int edgeStonePoofParticles() {
        return new Tunable("edgeStonePoofParticles", 1, 64, 12).intValue();
    }
}
