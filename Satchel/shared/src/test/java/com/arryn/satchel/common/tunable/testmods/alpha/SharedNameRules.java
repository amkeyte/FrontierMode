package com.arryn.satchel.common.tunable.testmods.alpha;

import com.arryn.satchel.common.tunable.Tunable;

/** Shares its simple name with a class of the second test mod, so both make one key. */
public final class SharedNameRules {

    private SharedNameRules() {}

    public static int size() {
        return new Tunable("size", 0, 100, 1).intValue();
    }
}
