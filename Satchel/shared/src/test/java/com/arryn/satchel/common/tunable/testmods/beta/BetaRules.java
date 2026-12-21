package com.arryn.satchel.common.tunable.testmods.beta;

import com.arryn.satchel.common.tunable.Tunable;

/** A Rules class of the second test mod. */
public final class BetaRules {

    private BetaRules() {}

    public static float speed() {
        return new Tunable("speed", 0.0f, 10.0f, 1.5f).floatValue();
    }
}
