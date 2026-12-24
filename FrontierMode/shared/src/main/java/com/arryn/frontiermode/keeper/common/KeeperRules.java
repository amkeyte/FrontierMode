package com.arryn.frontiermode.keeper.common;

import com.arryn.satchel.common.tunable.Tunable;

/** The Keeper module's numbers. Accessor methods, not fields: a {@link Tunable} is constructed fresh at point of use. */
public final class KeeperRules {

    private KeeperRules() {
    }

    /**
     * How far from its anchor a new Keeper looks for an old pad to take, in blocks, in x and z (keeper/creation.md § An
     * old pad in reach). A longer range makes fewer pads, and early Keepers that more often stay on the pad just emptied.
     */
    public static int padReuseRange() {
        return new Tunable("padReuseRange", 0, 128, 10).intValue();
    }
}
