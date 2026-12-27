package com.arryn.satchel.server.commands;

import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.guts.LogicalFoundation;
import com.arryn.satchel.common.monitor.Monitor;
import com.arryn.satchel.common.monitor.MonitorHook;
import com.arryn.satchel.common.platform.PlatformBound;
import com.arryn.satchel.common.util.out.OUT;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.List;

/**
 * {@code /satchel monitor} -- what has used the server's time over the last 1,200 ticks, from the
 * {@link Monitor}. {@code /satchel monitor all} writes every item to the log. Read-only, and shows the server side.
 */
@PlatformBound(reason = "commands")
@MonitorHook(why = "shows what the monitor recorded, as /satchel monitor")
public final class MonitorCommands {

    private MonitorCommands() {
    }

    /** Adds {@code /satchel monitor}, for permission level 2. */
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("satchel")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.literal("monitor")
                                .executes(ctx -> show(ctx, false))
                                .then(Commands.literal("all")
                                        .executes(ctx -> show(ctx, true))))
        );
    }

    /** The loader's event for adding commands. */
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    private static int show(CommandContext<CommandSourceStack> ctx, boolean every) {
        if (!Satchel.isReady()) {
            ctx.getSource().sendFailure(Component.literal("[Monitor] Satchel is not ready."));
            return 0;
        }
        LogicalFoundation foundation = Satchel.require();
        Monitor monitor = foundation.monitor();
        if (monitor.lastTick() == null) {
            ctx.getSource().sendFailure(Component.literal(
                    "[Monitor] No tick has been recorded: the monitor is switched off or has not seen a tick yet."));
            return 0;
        }

        List<String> lines = monitor.report(every);
        if (every) {
            for (String line : lines) OUT.info(line);
            ctx.getSource().sendSuccess(() -> Component.literal("[Monitor] Wrote " + (lines.size() - 1)
                    + " items to the log."), false);
        } else {
            for (String line : lines) ctx.getSource().sendSuccess(() -> Component.literal("[Monitor] " + line), false);
        }
        return lines.size();
    }
}
