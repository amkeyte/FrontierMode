package com.arryn.frontiermode.admin.server.commands;

import com.arryn.frontiermode.admin.AdminToolsRegisters;
import com.arryn.frontiermode.difficulty.common.ArmorSwitchSet;
import com.arryn.frontiermode.difficulty.server.DifficultyAPI;
import com.arryn.satchel.common.util.StackData;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.player.Player;

/**
 * {@code /admin}, permission level 2. {@code deathstick} and {@code inspectstick} each hand the caller an admin tool: a
 * plain vanilla stick carrying an admin-only enchantment, with the tool's name. That is the only way to get one, since
 * neither is in the recipe book or a creative tab. {@code debug armor-adjustment} turns armor adjustment on or off for
 * the world.
 */
// see wiki frontiermode/architecture/admin-tools § The tools, § The armor adjustment switch
public final class AdminCommands {

    private AdminCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("admin")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.literal("deathstick")
                                .executes(ctx -> giveStick(ctx, AdminToolsRegisters.DEATH_TOUCH, "Death Stick")))
                        .then(Commands.literal("inspectstick")
                                .executes(ctx -> giveStick(ctx, AdminToolsRegisters.INSPECT, "Inspect Stick")))
                        // "debug view" is a client command under the same literal; the client's dispatcher passes
                        // what it does not know on to the server, so this one arrives here.
                        .then(Commands.literal("debug")
                                .then(Commands.literal("armor-adjustment")
                                        .then(Commands.argument("on", BoolArgumentType.bool())
                                                .executes(ctx -> setArmorAdjustment(ctx,
                                                        BoolArgumentType.getBool(ctx, "on"))))))
        );
    }

    private static int setArmorAdjustment(CommandContext<CommandSourceStack> ctx, boolean on) {
        if (DifficultyAPI.setArmorAdjustment(ctx.getSource().getLevel(), on) == ArmorSwitchSet.NOT_AVAILABLE) {
            ctx.getSource().sendFailure(Component.literal("[Admin][Debug] The armor adjustment switch is not available"
                    + " yet: the Overworld's scope is not ready. Try again in a moment."));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("[Admin][Debug] Armor adjustment: "
                + (on ? "ON" : "OFF")), false);
        return 1;
    }

    private static int giveStick(CommandContext<CommandSourceStack> ctx, ResourceLocation enchantment, String name)
            throws CommandSyntaxException {
        Player player = ctx.getSource().getPlayerOrException();

        ItemStack stick = new ItemStack(Items.STICK);
        StackData.enchant(stick, player.level(), enchantment, 1);
        StackData.setCustomName(stick, Component.literal(name));

        if (!player.getInventory().add(stick)) {
            player.drop(stick, false);
        }

        ctx.getSource().sendSuccess(() -> Component.literal("[Admin] Gave a " + name + "."), false);
        return 1;
    }
}
