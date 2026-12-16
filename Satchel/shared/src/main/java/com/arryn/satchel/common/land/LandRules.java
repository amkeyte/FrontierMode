package com.arryn.satchel.common.land;

import com.arryn.satchel.common.tunable.Tunable;

/** The land builder's numbers. */
public final class LandRules {

    /** Headroom, in milliseconds, at which the server counts as having time to spare. */
    static final long SPARE_HEADROOM_MILLIS = 10;

    /** Ticks running with time to spare before one more order is allowed. */
    static final int SPARE_TICKS_PER_STEP = 20;

    /** While the server stays late, the limit is halved again every this many ticks. */
    static final int LATE_TICKS_PER_STEP = 10;

    /** Further behind than this, in milliseconds, no new order is placed. */
    static final long HOLD_BEHIND_MILLIS = 1000;

    private LandRules() {}

    /** The most chunks on order at once. 0 holds every new order. */
    public static int maxOnOrder() {
        return new Tunable("maxOnOrder", 0, 32, 8).intValue();
    }
}
