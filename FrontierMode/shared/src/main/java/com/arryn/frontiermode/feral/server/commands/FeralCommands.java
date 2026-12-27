package com.arryn.frontiermode.feral.server.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

/**
 * Registers {@code /feral}, which holds one debug command. A root of its own beside {@code /border} and {@code /boss}.
 */
public final class FeralCommands {

    private FeralCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("feral")
                        .requires(src -> src.hasPermission(2))
                        .then(debug())
        );
    }

    private static ArgumentBuilder<CommandSourceStack, ?> debug() {
        return Commands.literal("debug")
                // /feral debug spawn [count]
                .then(Commands.literal("spawn")
                        .executes(ctx -> FeralCommandHandler.spawnTestHostiles(ctx, 10))
                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 200))
                                .executes(ctx -> FeralCommandHandler.spawnTestHostiles(
                                        ctx, IntegerArgumentType.getInteger(ctx, "count")))
                        )
                );
    }
}
