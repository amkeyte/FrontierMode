package com.arryn.frontiermode.keeper.common;

import com.arryn.satchel.common.tunable.Tunable;

/** The Keeper module's numbers. Accessor methods, not fields: a {@link Tunable} is built where it is read. */
public final class KeeperRules {

    private KeeperRules() {
    }

    /**
     * How far from its anchor a new Keeper looks for an old pad to take, in blocks, in x and z. A longer range makes
     * fewer pads, and early Keepers that more often stay on the pad just emptied.
     */
    // see wiki frontiermode/architecture/keeper/creation § An old pad in reach
    public static int padReuseRange() {
        return new Tunable("padReuseRange", 0, 128, 10).intValue();
    }
}
