package com.arryn.frontiermode.bosstell.server.commands;

import com.arryn.frontiermode.boss.BossAPI;
import com.arryn.frontiermode.boss.common.fixture.BossRecord;
import com.arryn.frontiermode.keeper.KeeperAPI;
import com.arryn.frontiermode.keeper.common.fixture.KeeperRecord;
import com.arryn.frontiermode.boss.server.commands.BossSelector;
import com.arryn.frontiermode.boss.server.commands.BossSelectorArgumentType;
import com.arryn.frontiermode.boss.server.commands.BossSelectorResult;
import com.arryn.frontiermode.bosstell.BossTellRegisters;
import com.arryn.frontiermode.bosstell.common.CompassAttunement;
import com.arryn.frontiermode.bosstell.common.CompassLogic;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;

import java.util.List;
import java.util.Optional;

/**
 * Registers {@code /boss debug compass <selector>}, under the {@code /boss debug} that {@code BossCommands} registers.
 */
public final class BossTellCommands {

    private BossTellCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        // Brigadier merges this "boss" root into the one that BossCommands registered before it, node by node, so
        // "compass" joins the "debug" that is there. The merge carries over a node's command and children and never its
        // requirement, so the requires() here does nothing: BossCommands' own governs, and it asks for the same level.
        dispatcher.register(
                Commands.literal("boss")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.literal("debug")
                                .then(Commands.literal("compass")
                                        .then(Commands.argument("selector", BossSelectorArgumentType.selector())
                                                .executes(ctx -> compass(
                                                        ctx,
                                                        BossSelectorArgumentType.getSelector(ctx, "selector")
                                                ))
                                        )
                                )
                        )
        );
    }

    private static Component msg(String m) {
        return Component.literal("[Boss] " + m);
    }

    /**
     * Makes an Admin Compass locked on the selected boss and hands it to the caller. This is the only way to get one:
     * the crafting recipe makes a blank Amethyst Compass. The selector has to come down to exactly one boss, since a
     * compass locks onto one target, so a selector that matches more, {@code @all} included, is refused.
     */
    // see wiki frontiermode/architecture/special-compass § Registration: item, enchantments, and the crafting recipe
    private static int compass(CommandContext<CommandSourceStack> ctx, BossSelectorResult selector)
            throws CommandSyntaxException {

        Player sp = ctx.getSource().getPlayerOrException();

        List<BossRecord> matches = BossSelector.resolve(selector, sp);

        if (matches.isEmpty()) {
            ctx.getSource().sendFailure(msg("No bosses matched selector."));
            return 0;
        }
        if (matches.size() > 1) {
            ctx.getSource().sendFailure(msg("Selector matched " + matches.size()
                    + " bosses -- the compass needs exactly one. Use a bare index or @nearest."));
            return 0;
        }

        BossRecord record = matches.get(0);

        Optional<KeeperRecord> keeperOpt = KeeperAPI.keepers(sp.level()).flatMap(k -> k.get(record.bossId()));
        if (keeperOpt.isEmpty()) {
            ctx.getSource().sendFailure(msg("Boss " + record.displayBossId()
                    + " has no Keeper record yet -- try again in a moment."));
            return 0;
        }

        ItemStack stack = new ItemStack(BossTellRegisters.AMETHYST_COMPASS.get());
        Optional<GlobalPos> target = BossAPI.resolveLivePosition(sp.level(), record.bossId())
                .map(pos -> GlobalPos.of(sp.level().dimension(), pos));
        CompassAttunement.lock(stack, new CompassAttunement.Lock(record.bossId(), target, sp.getUUID(),
                KeeperAPI.pathPositionOf(keeperOpt.get()), CompassLogic.NO_ENCHANT, true));

        if (!sp.getInventory().add(stack)) {
            sp.drop(stack, false);
        }

        ctx.getSource().sendSuccess(
                () -> msg("Admin Compass locked onto boss " + record.displayBossId() + "."), false);
        return 1;
    }
}
