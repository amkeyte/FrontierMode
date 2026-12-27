package com.arryn.frontiermode.boss.server.commands;

import com.arryn.frontiermode.boss.BossAPI;
import com.arryn.frontiermode.boss.common.DefeatOutcome;
import com.arryn.frontiermode.boss.common.fixture.MaterializeOutcome;
import com.arryn.frontiermode.boss.common.fixture.BossDisplay;
import com.arryn.frontiermode.boss.common.BossKind;
import com.arryn.frontiermode.boss.common.BossKinds;
import com.arryn.frontiermode.boss.common.fixture.BossFixture;
import com.arryn.frontiermode.boss.common.fixture.BossRecord;
import com.arryn.frontiermode.border.common.fixture.Border;
import com.arryn.frontiermode.border.common.fixture.Result;
import com.arryn.frontiermode.border.server.commands.BorderSelector;
import com.arryn.frontiermode.border.server.commands.BorderSelectorResult;
import com.arryn.frontiermode.core.RecordChange;
import com.arryn.frontiermode.core.InfoPrinter;
import com.arryn.frontiermode.core.InfoRequest;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.util.Ids;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * What each {@code /boss} command does. {@link BossCommands} parses them and calls in here once per boss its selector
 * matched, or once for all of them for {@code info}; each answers the player and returns how many it acted on.
 */
// see wiki frontiermode/architecture/boss-commands
public final class BossCommandHandler {

    private BossCommandHandler() {
    }

    private static Component msg(String m) {
        return Component.literal("[Boss] " + m);
    }

    // ------------------------------------------------------------
    // INFO
    // ------------------------------------------------------------

    /**
     * {@code /boss info}: for each selected boss, the base header, then what the modules add about it. A boss's
     * subject is its body if it is loaded, otherwise its base record; one {@link InfoRequest} carries them all, and
     * the shared printer prints each subject's lines together. The header is added the way the Inspect Stick adds its
     * own, ahead of what the consumers add.
     */
    // see wiki frontiermode/architecture/boss/presentation § Commands and the Info report
    public static int info(CommandContext<CommandSourceStack> ctx, List<BossRecord> bosses) {
        Level level = ctx.getSource().getLevel();

        Optional<BossFixture> fixtureOpt = BossAPI.bosses(level);
        if (fixtureOpt.isEmpty()) {
            ctx.getSource().sendFailure(msg("Boss data not available for this level yet."));
            return 0;
        }
        BossFixture fixture = fixtureOpt.get();

        List<Object> subjects = new ArrayList<>();
        List<String> headers = new ArrayList<>();
        for (BossRecord record : bosses) {
            Optional<Entity> body = record.materialized()
                    ? Satchel.require().egress().getEntity(level, record.bossEntityId())
                    : Optional.empty();
            subjects.add(body.isPresent() ? body.get() : record);
            // The index a bare number selects by, so that a boss can be named without counting the list.
            headers.add("[Boss] " + BossDisplay.header(record, fixture.all().indexOf(record)));
        }

        InfoRequest request = new InfoRequest(level, subjects, ctx.getSource().getEntity() instanceof Player asker ? asker : null);
        for (int i = 0; i < subjects.size(); i++) {
            String header = headers.get(i);
            request.add(subjects.get(i), "boss", () -> header);
        }
        InfoPrinter.report(request, line -> ctx.getSource().sendSuccess(() -> Component.literal(line), false));
        return bosses.size();
    }

    // ------------------------------------------------------------
    // DELETE
    // ------------------------------------------------------------

    public static int delete(CommandContext<CommandSourceStack> ctx, UUID id) {
        Level level = ctx.getSource().getLevel();

        // removeBoss() and not BossFixture.remove(): it also marks the Boss retiring and discards the body.
        RecordChange removed = BossAPI.removeBoss(level, id);
        if (removed != RecordChange.DONE) {
            ctx.getSource().sendFailure(msg("No boss record to remove: " + id
                    + " (or boss data not available for this level yet)."));
            return 0;
        }

        ctx.getSource().sendSuccess(() -> msg("Removed boss record " + id), false);
        return 1;
    }

    // ------------------------------------------------------------
    // ATTACH
    // ------------------------------------------------------------

    /**
     * Gives an existing Border on the path that has no Keeper a new one: the kind's {@code attachToBorder}
     * creates it for the selected Border and clears that Border from {@code pendingAttach}.
     *
     * <p>The argument is a Border selector and not a boss selector, since the boss does not exist yet.
     * {@code BorderSelector.resolveSingle} throws unless it matches exactly one Border.
     */
    // see wiki frontiermode/architecture/keeper/creation § Boss-less path layers and attach
    public static int attach(CommandContext<CommandSourceStack> ctx, BorderSelectorResult selector)
            throws CommandSyntaxException {

        Player sp = ctx.getSource().getPlayerOrException();
        Level level = ctx.getSource().getLevel();

        Border border = BorderSelector.resolveSingle(selector, sp);

        if (BossAPI.bosses(level).isEmpty()) {
            ctx.getSource().sendFailure(msg("Boss data not available for this level yet."));
            return 0;
        }
        // /boss attach is a kind's verb (BossKind.attachToBorder): the command asks for the kind that offers it and
        // names no module.
        Optional<BossKind> kindOpt = BossKinds.offeringAttach();
        if (kindOpt.isEmpty()) {
            ctx.getSource().sendFailure(msg("/boss attach does not apply: no boss kind offers it."));
            return 0;
        }
        BossKind kind = kindOpt.get();

        // The Border need not be pending: clearing one that is not does nothing. The Tell and Sentinel curves are the
        // downstream modules' answer to the Keeper's KeeperCreated event.
        Optional<BossRecord> recordOpt = kind.attachToBorder(level, border);
        if (recordOpt.isEmpty()) {
            ctx.getSource().sendFailure(msg("Rejected: could not create a boss record for border "
                    + border.id() + " (a boss needs layer 1 or more -- see server log)."));
            return 0;
        }
        BossRecord record = recordOpt.get();

        ctx.getSource().sendSuccess(
                () -> msg("Attached boss " + record.bossId() + " to border " + border.id() + "."),
                false
        );
        return 1;
    }

    // ------------------------------------------------------------
    // MOB SPAWN
    // ------------------------------------------------------------

    public static int mobSpawn(CommandContext<CommandSourceStack> ctx, UUID id) {
        Level level = ctx.getSource().getLevel();

        MaterializeOutcome outcome = BossAPI.forceMaterialize(level, id);
        return switch (outcome) {
            case SPAWNED -> {
                ctx.getSource().sendSuccess(() -> msg("Force-spawned boss " + id), false);
                yield 1;
            }
            case SPAWNED_REPLACING -> {
                ctx.getSource().sendSuccess(() -> msg("Boss " + id + " was recorded as spawned but no entity"
                        + " was present -- spawned a fresh one at its spot."), false);
                yield 1;
            }
            case TELEPORTED_HOME -> {
                ctx.getSource().sendSuccess(() -> msg("Boss " + id + " was already alive -- teleported it back"
                        + " to its spot."), false);
                yield 1;
            }
            case NOT_POSITIONED -> {
                ctx.getSource().sendFailure(msg("Boss " + id + " has no position yet -- still looking for a spot."
                        + " Try again in a moment."));
                yield 0;
            }
            case NO_RECORD -> {
                ctx.getSource().sendFailure(msg("No boss record for id " + id
                        + " (or boss data not available for this level yet)."));
                yield 0;
            }
            case DEFEATED -> {
                ctx.getSource().sendFailure(msg("Boss " + id + " is defeated. /boss mob spawn does not bring a"
                        + " defeated boss back; /boss attach makes a new one."));
                yield 0;
            }
            case NOT_READY -> {
                ctx.getSource().sendFailure(msg("Boss " + Ids.shortId(id) + " is not ready to spawn yet. It spawns"
                        + " by itself once its site is."));
                yield 0;
            }
            case DECLINED -> {
                ctx.getSource().sendFailure(msg("Could not spawn boss " + id
                        + " -- the entity could not be created or added at its stored position."
                        + " See the server log."));
                yield 0;
            }
        };
    }

    // ------------------------------------------------------------
    // DEFEAT
    // ------------------------------------------------------------

    /**
     * Defeats a boss without a fight, through {@link BossAPI#forceDefeat}: the record is marked defeated and the
     * kind's {@code onDefeat} runs as it does after a fight (for a Keeper, the Border grows and the next Keeper
     * is queued), but no reward is paid. The boss is named by short id and kind, and the kind's message says the
     * rest.
     */
    public static int defeat(CommandContext<CommandSourceStack> ctx, UUID id) {
        Level level = ctx.getSource().getLevel();

        // Named before the defeat, so every line below says which boss it is about.
        String fallen = Ids.shortId(id) + BossAPI.bosses(level).flatMap(fixture -> fixture.get(id))
                .map(record -> " (" + record.kind() + ")").orElse("");

        DefeatOutcome outcome = BossAPI.forceDefeat(level, id);

        // A defeat whose cascade the kind withheld (a Keeper off the path, or another alive on its Border) still went
        // through, and the kind's message says so.
        if (!outcome.wentThrough()) {
            ctx.getSource().sendFailure(
                    msg("Failed to force-defeat boss " + fallen + ": " + outcome.message())
            );
            return 0;
        }

        ctx.getSource().sendSuccess(
                () -> msg("Boss " + fallen + ": " + outcome.message()),
                false
        );
        return 1;
    }

    // ------------------------------------------------------------
    // DEBUG GOTO
    // ------------------------------------------------------------

    public static int debugGoto(CommandContext<CommandSourceStack> ctx, UUID id)
            throws CommandSyntaxException {

        Player sp = ctx.getSource().getPlayerOrException();
        Level level = ctx.getSource().getLevel();

        Optional<BossFixture> fixtureOpt = BossAPI.bosses(level);
        if (fixtureOpt.isEmpty()) {
            ctx.getSource().sendFailure(msg("Boss data not available for this level yet."));
            return 0;
        }

        Optional<BossRecord> recordOpt = fixtureOpt.get().get(id);
        if (recordOpt.isEmpty()) {
            ctx.getSource().sendFailure(msg("Boss not found: " + id));
            return 0;
        }
        BossRecord record = recordOpt.get();

        // A boss with no position yet has nowhere to go to.
        if (!record.positioned()) {
            ctx.getSource().sendFailure(msg("Boss " + id
                    + " has no position yet -- still looking for a spot."));
            return 0;
        }

        // The stored position, whether or not the body is there. The spot was scored for footing before it was
        // committed, so it is rarely inside terrain.
        BlockPos pos = record.position();
        sp.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);

        ctx.getSource().sendSuccess(
                () -> msg("Teleported to boss " + id + "'s stored position."),
                false
        );
        return 1;
    }

    // ------------------------------------------------------------
    // DEBUG DISTANCE: how far, before a debug goto
    // ------------------------------------------------------------

    public static int debugDistance(CommandContext<CommandSourceStack> ctx, UUID id)
            throws CommandSyntaxException {

        Player sp = ctx.getSource().getPlayerOrException();
        Level level = ctx.getSource().getLevel();

        Optional<BossFixture> fixtureOpt = BossAPI.bosses(level);
        if (fixtureOpt.isEmpty()) {
            ctx.getSource().sendFailure(msg("Boss data not available for this level yet."));
            return 0;
        }

        Optional<BossRecord> recordOpt = fixtureOpt.get().get(id);
        if (recordOpt.isEmpty()) {
            ctx.getSource().sendFailure(msg("Boss not found: " + id));
            return 0;
        }
        BossRecord record = recordOpt.get();

        if (!record.positioned()) {
            ctx.getSource().sendFailure(msg("Boss " + id
                    + " has no position yet -- still looking for a spot."));
            return 0;
        }

        BlockPos pos = record.position();
        double dx = (pos.getX() + 0.5) - sp.getX();
        double dy = pos.getY() - sp.getY();
        double dz = (pos.getZ() + 0.5) - sp.getZ();
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);

        ctx.getSource().sendSuccess(
                () -> msg(String.format(
                        "Boss %s is %.1f blocks away (pos: %d, %d, %d).",
                        id, dist, pos.getX(), pos.getY(), pos.getZ()
                )),
                false
        );
        return 1;
    }
}
