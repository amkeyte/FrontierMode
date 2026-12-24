package com.arryn.frontiermode.boss;

import com.arryn.frontiermode.core.EntityScales;
import com.arryn.frontiermode.boss.server.commands.BossCommands;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.config.JigPolicies;
import com.arryn.satchel.common.util.out.OUT;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;

/**
 * Entry point for initializing and hooking the Boss subsystem. Depends on Border -- must be
 * initialized after {@code BorderModule.init()}, never the reverse. See
 * wiki/frontiermode/architecture/boss.md for the design. The module is a root: one line per config, each config a class
 * beside its handlers ({@link BossJigConfig}, {@link BossMobJigConfig}), the commands, and the registration of
 * {@link BossScaleSource}.
 */
public final class BossModule {

    private BossModule() {
    }

    public static void init() {
        OUT.info("[Boss] init(): Module initiating.");
        Satchel.registerJig(JigPolicies.SideApplicability.BOTH, () -> BossJigConfig.build());
        Satchel.registerJig(JigPolicies.SideApplicability.BOTH, () -> BossMobJigConfig.build());
        EntityScales.register(new BossScaleSource());
    }

    /** Registers {@code /boss} commands. */
    public static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        BossCommands.register(dispatcher);
    }
}
