package com.arryn.frontiermode.admin;

import com.arryn.frontiermode.admin.common.DebugViewTick;
import com.arryn.frontiermode.admin.common.SoulboundStash;
import com.arryn.frontiermode.admin.server.commands.AdminCommands;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.config.JigPolicies;
import com.arryn.satchel.common.trinket.Order;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;

/**
 * Entry point for the admin and debug tools: plain sticks carrying an admin-only enchantment, handed out by
 * {@code /admin}, and the client's debug view. It contributes the two Trinkets and registers the {@code /admin}
 * command, and has no jig of its own. The consumer bodies are {@link AdminToolHandlers}'s, and the report they print is
 * the Info report in {@code core}.
 */
// see wiki frontiermode/architecture/admin-tools
public final class AdminToolsModule {

    private AdminToolsModule() {
    }

    public static void init() {
        Satchel.contributePlayerTrinket("frontiermode:admin", JigPolicies.SideApplicability.SERVER, Order.NORMAL,
                SoulboundStash.class, () -> new SoulboundStash());
        Satchel.contributePlayerTrinket("frontiermode:admin", JigPolicies.SideApplicability.CLIENT, Order.NORMAL,
                DebugViewTick.class, () -> new DebugViewTick());
    }

    public static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        AdminCommands.register(dispatcher);
    }
}
