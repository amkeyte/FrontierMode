package com.arryn.frontiermode.bosstell;

import com.arryn.frontiermode.bosstell.common.CompassRefresh;
import com.arryn.frontiermode.bosstell.server.commands.BossTellCommands;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.config.JigPolicies;
import com.arryn.satchel.common.trinket.Order;
import com.arryn.satchel.common.util.out.OUT;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;

/**
 * Entry point of the Tell module: the signals that lead a player to a Keeper. It holds the Amethyst Compass and the
 * Admin Compass, which are one item, the Amethyst Eye, and the environmental tells, the sounds and particles near a
 * living Keeper.
 *
 * <p>The module is a root: its jig ({@link TellJigConfig}), its Trinket ({@link CompassRefresh}) and its commands. Its
 * items, its entity type and the ids of its enchantments are in {@link BossTellRegisters}, and each line's mod entry
 * registers its ingress ({@code BossTellIngress}).
 */
// see wiki frontiermode/architecture/special-compass § Lives in BossTellModule, not BossBundle and not a BorderModule file,
//     wiki frontiermode/architecture/discovery-systems § Environmental Tells
public final class BossTellModule {

    private BossTellModule() {
    }

    public static void init() {
        OUT.info("[BossTell] init(): Module initiating.");
        Satchel.registerJig(JigPolicies.SideApplicability.SERVER, () -> TellJigConfig.build());
        Satchel.contributePlayerTrinket("frontiermode:bosstell", JigPolicies.SideApplicability.SERVER, Order.NORMAL,
                CompassRefresh.class, () -> new CompassRefresh());
    }

    public static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        BossTellCommands.register(dispatcher);
    }
}
