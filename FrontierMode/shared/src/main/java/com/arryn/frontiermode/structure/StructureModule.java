package com.arryn.frontiermode.structure;

import com.arryn.frontiermode.boss.BossPositionListeners;
import com.arryn.frontiermode.structure.server.commands.StructureCommands;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.config.JigPolicies;
import com.arryn.satchel.common.util.out.OUT;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;

/**
 * The structure module: things that stand in the world and keep a record of their own, which today is the Cairn. It
 * uses Boss, Keeper and Border from outside, and none of them imports it: a boss's position reaches it through
 * {@link com.arryn.frontiermode.boss.BossPositionListeners}.
 *
 * <p>This class registers the jig and the commands and nothing more. Where the rest is:
 * <ul>
 * <li>the cap block: {@link StructureRegisters};</li>
 * <li>placement: {@link CairnPlacementTick} and {@link CairnPlacer};</li>
 * <li>the pulse, and the ping a Cairn makes by itself: {@link CairnPulse} and {@link CairnChime};</li>
 * <li>what a broken cap does: {@link CairnHandlers};</li>
 * <li>what a settled boss position does: {@link StructureBossHandlers};</li>
 * <li>the Cairn records, for other packages: {@link StructureAPI}.</li>
 * </ul>
 */
// see wiki frontiermode/architecture/cairn § Module: StructureModule, not BossBundle or BossTellModule
public final class StructureModule {

    private StructureModule() {
    }

    public static void init() {
        OUT.info("[Structure] init(): Module initiating.");
        Satchel.registerJig(JigPolicies.SideApplicability.SERVER, () -> StructureJigConfig.build());
        BossPositionListeners.register(StructureBossHandlers::onBossPositioned);
    }

    public static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        StructureCommands.register(dispatcher);
    }
}
