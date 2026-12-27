package com.arryn.frontiermode.feral;

import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.feral.server.FeralAPI;
import com.arryn.frontiermode.feral.server.FeralPlayerTick;
import com.arryn.frontiermode.feral.server.FeralPresence;
import com.arryn.frontiermode.feral.server.commands.FeralCommands;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.config.JigPolicies;
import com.arryn.satchel.common.trinket.Order;
import com.arryn.satchel.common.util.out.OUT;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;

/**
 * Entry point of the Feral module: in the Wilds every hostile is Feral, as tough as the path tip's position (the
 * highest level the player has attained) makes it.
 *
 * <p>Feral asks Border where the Wilds are ({@link BorderAPI#frontierDistanceAt(net.minecraft.world.level.Level,
 * net.minecraft.core.BlockPos)}), and Border knows nothing of Feral.
 *
 * <p>Feral saves nothing of its own and has no jig. Which mobs are Feral, and which of those are pack members, is the
 * record on the mob ({@link FeralData}). The Feral mobs in the level now are {@link FeralPresence}, a Trinket on the
 * level host, and what Feral does for each player is {@link FeralPlayerTick}, a Trinket on the player host. Each line's
 * mod entry registers the ingress ({@code FeralIngress}), and {@code SpawnCoordinator} calls the two entry points of
 * {@link FeralAPI}.
 */
// see wiki frontiermode/architecture/feral § Its own module, not folded into Border or Boss
public final class FeralModule {

    private FeralModule() {
    }

    public static void init() {
        OUT.info("[Feral] init(): Module initiating.");
        Satchel.contributeLevelTrinket("frontiermode:feral", JigPolicies.SideApplicability.SERVER, Order.EARLY,
                FeralPresence.class, () -> new FeralPresence());
        Satchel.contributePlayerTrinket("frontiermode:feral", JigPolicies.SideApplicability.SERVER, Order.NORMAL,
                FeralPlayerTick.class, () -> new FeralPlayerTick());
    }

    public static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        FeralCommands.register(dispatcher);
    }
}
