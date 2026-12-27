package com.arryn.frontiermode.border.server.commands;

import com.arryn.frontiermode.border.common.SwitchSet;
import com.arryn.frontiermode.core.server.MobSpawns;
import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.border.server.SicknessSwitch;
import com.arryn.frontiermode.border.common.fixture.Border;
import com.arryn.frontiermode.border.common.fixture.BorderDisplay;
import com.arryn.frontiermode.border.common.fixture.Result;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;

import java.util.UUID;

/**
 * What each {@code /border} command does. {@link BorderCommands} parses them and calls in here once per Border its
 * selector matched; each answers the player and returns how many it acted on.
 */
@SuppressWarnings("SameReturnValue")
public final class BorderCommandHandler {

    private BorderCommandHandler() {
    }

    private static Component msg(String m) {
        return Component.literal("[Border] " + m);
    }

    // ------------------------------------------------------------
    // ADD
    // ------------------------------------------------------------

    public static int addExplicit(
            CommandContext<CommandSourceStack> ctx,
            BlockPos pos,
            int radius,
            int layer
    ) {
        Level level = ctx.getSource().getLevel();

        Result result = BorderAPI.addBorder(level, pos, radius, layer);
        if (!result.isSuccess()) {
            ctx.getSource().sendFailure(msg("Rejected: " + result.message()));
            return 0;
        }

        Border border = result.border();
        ctx.getSource().sendSuccess(
                () -> msg("Created border " + border.id()),
                false
        );
        return 1;
    }

    public static int addHere(
            CommandContext<CommandSourceStack> ctx,
            int radius,
            int layer
    ) throws CommandSyntaxException {

        Player sp = ctx.getSource().getPlayerOrException();

        Result result = BorderAPI.addBorder(
                sp.level(),
                sp.blockPosition(),
                radius,
                layer
        );
        if (!result.isSuccess()) {
            sp.sendSystemMessage(msg("Rejected: " + result.message()));
            return 0;
        }

        Border border = result.border();
        sp.sendSystemMessage(
                msg("Created border " + border.id() + " at your location")
        );
        return 1;
    }

    // ------------------------------------------------------------
    // DELETE
    // ------------------------------------------------------------

    public static int delete(
            CommandContext<CommandSourceStack> ctx,
            UUID id
    ) {
        Result result = BorderAPI.removeBorder(ctx.getSource().getLevel(), id);

        if (!result.isSuccess()) {
            ctx.getSource().sendFailure(msg("Failed to remove border: " + result.message()));
            return 0;
        }

        ctx.getSource().sendSuccess(
                () -> msg("Removed border " + id),
                false
        );
        return 1;
    }

    // ------------------------------------------------------------
    // INFO
    // ------------------------------------------------------------

    public static int info(
            CommandContext<CommandSourceStack> ctx,
            UUID id
    ) {

        Level level = ctx.getSource().getLevel();

        BorderAPI.border(level, id).ifPresentOrElse(
                b -> {
                    // LEV is the Border's position on the path and LAY its layer. The two are unrelated, so both are
                    // shown.
                    int pathIndex = BorderAPI.PATH(level)
                            .map(p -> p.indexOf(id))
                            .orElse(-1);
                    // The same list /border delete <number> counts into (BorderSelector.resolveIndex).
                    int index = BorderAPI.CRUD(level)
                            .map(crud -> crud.all().stream().map(Border::id).toList().indexOf(id))
                            .orElseThrow();
                    ctx.getSource().sendSuccess(
                            () -> msg(BorderDisplay.shortInfo(b, index, pathIndex)),
                            false
                    );
                },
                () -> ctx.getSource().sendFailure(
                        msg("Border not found: " + id)
                )
        );
        return 1;
    }

    public static int debug(CommandContext<CommandSourceStack> ctx) {
        Level level = ctx.getSource().getLevel();

        var opt = BorderAPI.CRUD(level);

        if (opt.isEmpty()) {
            ctx.getSource().sendSuccess(
                    () -> Component.literal("[Border][Debug] Borders bundle: NOT PRESENT"),
                    false
            );
            return 0;
        }

        var borders = opt.get().all();

        ctx.getSource().sendSuccess(
                () -> Component.literal(
                        "[Border][Debug] Borders bundle present. Count = " + borders.size()
                ),
                false
        );

        return borders.size();
    }

    // DEBUG SICKNESS: one switch for the whole server. Sickness is looked at again at every refresh, so the switch
    // needs no pass over players already affected.
    public static int setSicknessEnabled(CommandContext<CommandSourceStack> ctx, boolean value) {
        if (SicknessSwitch.set(ctx.getSource().getServer(), value) == SwitchSet.NOT_AVAILABLE) {
            ctx.getSource().sendFailure(Component.literal("[Border][Debug] The sickness switch is not available yet: the"
                    + " Overworld's Border scope is not ready. Try again in a moment."));
            return 0;
        }

        ctx.getSource().sendSuccess(
                () -> Component.literal("[Border][Debug] Frontier Sickness " + (value ? "enabled" : "disabled")
                        + ". Already-granted effects on players still outside will keep running "
                        + "down on their own vanilla duration rather than being cleared instantly."),
                false
        );

        return 1;
    }

    // Test aid: spawns rabbits with DISPATCHED setup, so the loader's finalize-spawn event fires, which SpawnIngress
    // turns into MobSpawnFinalizing and SpawnCoordinator hands to SickWildlife and the other modules. /summon fires no
    // such event. This way the density roll can be tried on demand, without waiting for a natural spawn.
    private static final RandomSource DEBUG_RNG = RandomSource.create();

    public static int spawnTestAnimals(CommandContext<CommandSourceStack> ctx, int count) throws CommandSyntaxException {
        Player player = ctx.getSource().getPlayerOrException();
        ServerLevel level = ctx.getSource().getLevel();

        int spawned = 0;
        for (int i = 0; i < count; i++) {
            int dx = DEBUG_RNG.nextInt(29) - 14;
            int dz = DEBUG_RNG.nextInt(29) - 14;
            BlockPos ground = level.getHeightmapPos(
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    player.blockPosition().offset(dx, 0, dz));

            if (MobSpawns.spawn(level, EntityType.RABBIT, ground, MobSpawns.Setup.DISPATCHED).isPresent()) {
                spawned++;
            }
        }

        int finalSpawned = spawned;
        ctx.getSource().sendSuccess(
                () -> Component.literal(
                        "[Border][Debug] Spawned " + finalSpawned + "/" + count
                                + " test rabbits via a real FinalizeSpawn event (unlike /summon)."
                ),
                false
        );

        return spawned;
    }

}
