package com.arryn.frontiermode.structure.common;

import com.arryn.satchel.common.tunable.Tunable;

/**
 * The Cairn's numbers: how long placement tries, and how its pulse looks and sounds. Each is a {@link Tunable} built at
 * the read.
 */
public final class CairnRules {

    private CairnRules() {
    }

    /**
     * How many candidate spots a Cairn tries before giving up, one after another, so a boss ringed by water
     * or the Wilds gets fewer Cairns instead of a placement loop that never ends.
     */
    // see wiki frontiermode/architecture/cairn § Placement
    public static int cairnMaxAttempts() {
        return new Tunable("cairnMaxAttempts", 10, 2000, 200).intValue();
    }

    /** Gain of the ping played at the cap when the pulse fires. */
    // see wiki frontiermode/architecture/effects § Sound gain
    public static float pingGain() {
        return new Tunable("pingGain", 0f, 4f, 1.0f).floatValue();
    }

    /**
     * The average wait between a Cairn's unprompted pings, in seconds: each second it has one chance in this many.
     * 0 turns them off.
     */
    public static int chimeSeconds() {
        return new Tunable("chimeSeconds", 0, 600, 30).intValue();
    }

    /** Pitch of the ping played at the cap when the pulse fires. */
    public static float pingPitch() {
        return new Tunable("pingPitch", 0.5f, 2f, 1.0f).floatValue();
    }

    /**
     * The lowest the pulse's stream rises before it bends into the bearing, in blocks. Rolled between this and
     * {@link #launchHeightMax()} on every trigger, whatever the target's distance.
     */
    public static float launchHeightMin() {
        return new Tunable("launchHeightMin", 0f, 32f, 3.0f).floatValue();
    }

    /** The highest the stream rises, in blocks. */
    public static float launchHeightMax() {
        return new Tunable("launchHeightMax", 0f, 32f, 7.0f).floatValue();
    }

    /**
     * The most the pulse stream leans to one side as it leaves the cap, in degrees from straight up. Rolled
     * fresh every trigger, to either side of the bearing; 0 launches straight up.
     */
    public static float launchTiltMax() {
        return new Tunable("launchTiltMax", 0f, 90f, 69.0f).floatValue();
    }

    /**
     * The shortest the pulse's stream runs along the bearing after the bend, in blocks. Rolled between this and
     * {@link #streamLengthMax()} on every trigger. It is well short of the boss: enough to read the direction, not a
     * beam to the target.
     */
    public static float streamLengthMin() {
        return new Tunable("streamLengthMin", 0f, 64f, 5.0f).floatValue();
    }

    /** The longest the stream runs along the bearing, in blocks. */
    public static float streamLengthMax() {
        return new Tunable("streamLengthMax", 0f, 64f, 15.0f).floatValue();
    }
}
