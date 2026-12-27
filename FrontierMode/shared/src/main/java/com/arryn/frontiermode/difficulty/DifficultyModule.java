package com.arryn.frontiermode.difficulty;

import com.arryn.frontiermode.difficulty.server.ArmorAdjustmentSwitch;
import com.arryn.frontiermode.difficulty.server.DifficultyAPI;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.config.JigPolicies;
import com.arryn.satchel.common.trinket.Order;
import com.arryn.satchel.common.util.out.OUT;

/**
 * The stat ladder: every hostile mob in a Border carries a health and a damage multiplier, set once when it
 * appears, kept on the mob in Satchel's {@code MobData}. This module owns the formula, the numbers behind
 * it and the test of what counts as hostile, and it reads a player's armor for everything that answers it.
 * The Keeper, Sentinel, Feral and Diorite modules call it through {@link DifficultyAPI}. It depends on
 * Border for the ambient Difficulty lookup. It has no jig: it hears the game through
 * {@link DifficultyIngress}. Its one Trinket is the armor adjustment switch, on the level host.
 */
// see wiki frontiermode/architecture/difficulty
public final class DifficultyModule {

    private DifficultyModule() {
    }

    public static void init() {
        OUT.info("[Difficulty] init(): Module initiating.");
        Satchel.contributeLevelTrinket("frontiermode:difficulty", JigPolicies.SideApplicability.SERVER, Order.NORMAL,
                ArmorAdjustmentSwitch.class, () -> new ArmorAdjustmentSwitch());
    }
}
