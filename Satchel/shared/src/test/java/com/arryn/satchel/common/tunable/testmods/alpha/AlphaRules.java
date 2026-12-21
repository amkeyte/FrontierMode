package com.arryn.satchel.common.tunable.testmods.alpha;

import com.arryn.satchel.common.tunable.Tunable;

/** A Rules class of the first test mod. */
public final class AlphaRules {

    private AlphaRules() {}

    public static int count() {
        return new Tunable("count", 0, 100, 10).intValue();
    }

    public static int extra() {
        return new Tunable("extra", 0, 100, 3).intValue();
    }
}
