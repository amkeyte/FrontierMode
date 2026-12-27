package com.arryn.frontiermode;

import com.arryn.frontiermode.admin.AdminToolsModule;
import com.arryn.frontiermode.border.BorderModule;
import com.arryn.frontiermode.boss.BossModule;
import com.arryn.frontiermode.bosstell.BossTellModule;
import com.arryn.frontiermode.feral.FeralModule;
import com.arryn.frontiermode.structure.StructureModule;
import com.arryn.satchel.common.platform.PlatformBound;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;

/**
 * Registers each module's commands on the dispatcher, in a fixed order. Each line's {@code FrontierMode} calls
 * {@link #register} from its command-registration listener.
 */
// see wiki frontiermode/architecture/two-lines § The mod entry, start-up and commands
@PlatformBound(reason = "commands")
public final class FrontierCommands {

    private FrontierCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        BorderModule.registerCommands(dispatcher);
        BossModule.registerCommands(dispatcher);
        // Adds /boss debug compass to the /boss debug that BossModule registered. The order is for the reader alone:
        // Brigadier merges the two whichever comes first.
        BossTellModule.registerCommands(dispatcher);
        // Adds /boss structure debug goto to /boss in the same way.
        StructureModule.registerCommands(dispatcher);
        FeralModule.registerCommands(dispatcher);
        // /admin, a root of its own.
        AdminToolsModule.registerCommands(dispatcher);
    }
}
