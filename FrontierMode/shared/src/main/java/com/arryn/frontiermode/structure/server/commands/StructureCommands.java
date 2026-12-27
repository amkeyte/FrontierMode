package com.arryn.frontiermode.structure.server.commands;

import com.arryn.frontiermode.boss.common.fixture.BossRecord;
import com.arryn.frontiermode.boss.server.commands.BossSelector;
import com.arryn.frontiermode.boss.server.commands.BossSelectorArgumentType;
import com.arryn.frontiermode.boss.server.commands.BossSelectorResult;
import com.arryn.frontiermode.structure.StructureAPI;
import com.arryn.frontiermode.structure.common.fixture.CairnRecord;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.util.List;
import java.util.UUID;

/**
 * Registers {@code /boss structure debug goto <selector> [<cairn>]}, which teleports to a Cairn that tracks the
 * selected boss: the first, or the {@code <cairn>}th, counted from 1. Brigadier merges it into the {@code boss} root
 * that {@code BossCommands} registers.
 */
public final class StructureCommands {

    private StructureCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("boss")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.literal("structure")
                                .then(Commands.literal("debug")
                                        .then(Commands.literal("goto")
                                                .then(Commands.argument("selector", BossSelectorArgumentType.selector())
                                                        .executes(ctx -> goTo(
                                                                ctx,
                                                                BossSelectorArgumentType.getSelector(ctx, "selector"),
                                                                1
                                                        ))
                                                        .then(Commands.argument("cairn", IntegerArgumentType.integer(1))
                                                                .executes(ctx -> goTo(
                                                                        ctx,
                                                                        BossSelectorArgumentType.getSelector(ctx, "selector"),
                                                                        IntegerArgumentType.getInteger(ctx, "cairn")
                                                                ))
                                                        )
                                                )
                                        )
                                )
                        )
        );
    }

    private static Component msg(String m) {
        return Component.literal("[Structure] " + m);
    }

    private static int goTo(CommandContext<CommandSourceStack> ctx, BossSelectorResult selector, int cairnNumber)
            throws CommandSyntaxException {

        Player sp = ctx.getSource().getPlayerOrException();

        List<BossRecord> matches = BossSelector.resolve(selector, sp);

        if (matches.isEmpty()) {
            ctx.getSource().sendFailure(msg("No bosses matched selector."));
            return 0;
        }
        if (matches.size() > 1) {
            ctx.getSource().sendFailure(msg("Selector matched " + matches.size()
                    + " bosses -- goto needs exactly one. Use a bare index or @nearest."));
            return 0;
        }

        UUID bossId = matches.get(0).bossId();

        var fixtureOpt = StructureAPI.cairnFixture(sp.level());
        if (fixtureOpt.isEmpty()) {
            ctx.getSource().sendFailure(msg("Structure data not available for this level yet."));
            return 0;
        }

        List<CairnRecord> cairns = fixtureOpt.get().forBoss(bossId);
        if (cairns.isEmpty()) {
            ctx.getSource().sendFailure(msg("Boss " + bossId + " has no Cairn record -- a Keeper earns its"
                    + " first at path position 20, or its Cairns gave up finding ground."));
            return 0;
        }
        if (cairnNumber > cairns.size()) {
            ctx.getSource().sendFailure(msg("Boss " + bossId + " has " + cairns.size()
                    + " Cairn(s); there is no number " + cairnNumber + "."));
            return 0;
        }
        CairnRecord record = cairns.get(cairnNumber - 1);

        if (!record.placed()) {
            ctx.getSource().sendFailure(msg("Boss " + bossId + "'s Cairn " + cairnNumber + " of "
                    + cairns.size() + " hasn't been placed yet -- still waiting on a valid candidate."));
            return 0;
        }

        // The anchor is a solid block of the pad, with the pillar above it. An edge cell of the pad, one block up, is
        // solid
        // ground clear of the pillar.
        BlockPos anchor = record.anchorPos();
        BlockPos standingSpot = anchor.offset(1, 1, 0);
        sp.teleportTo(standingSpot.getX() + 0.5, standingSpot.getY(), standingSpot.getZ() + 0.5);

        ctx.getSource().sendSuccess(
                () -> msg("Teleported to boss " + bossId + "'s Cairn " + cairnNumber + " of "
                        + cairns.size() + "."), false);
        return 1;
    }
}
