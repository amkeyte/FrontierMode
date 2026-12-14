package com.arryn.frontiermode.border;

import com.arryn.frontiermode.border.client.WildsLoopTick;
import com.arryn.frontiermode.border.server.commands.BorderCommands;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.config.JigPolicies;
import com.arryn.satchel.common.trinket.Order;
import com.arryn.satchel.common.util.out.OUT;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;

/**
 * Entry point for the Border module (wiki/frontiermode/architecture/border.md): the foundation every other
 * module builds on, so it initializes first. The module is a root: registration lines and command registration
 * only.
 */
public final class BorderModule {
    private BorderModule() {
    }

    public static void init() {
        OUT.info("[Border] init(): Module initiating.");
        Satchel.registerJig(JigPolicies.SideApplicability.BOTH, () -> BorderJig.build());
        Satchel.registerJig(JigPolicies.SideApplicability.SERVER, () -> BorderPlayerJig.build());
        Satchel.contributePlayerTrinket("frontiermode:border", JigPolicies.SideApplicability.CLIENT, Order.NORMAL,
                WildsLoopTick.class, () -> new WildsLoopTick());
    }

    public static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        BorderCommands.register(dispatcher);
    }
}
