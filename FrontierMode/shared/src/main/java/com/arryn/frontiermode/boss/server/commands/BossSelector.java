package com.arryn.frontiermode.boss.server.commands;

import com.arryn.frontiermode.boss.BossAPI;
import com.arryn.frontiermode.boss.common.fixture.BossFixture;
import com.arryn.frontiermode.boss.common.fixture.BossRecord;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.util.Comparator;
import java.util.List;

/**
 * Parses and resolves {@code /boss}'s selector chain -- four modes (bare position /
 * {@code @nearest} / {@code @all} / {@code @none}). See
 * wiki/frontiermode/architecture/boss-commands.md's "Selector scheme" for the full design space
 * this is deliberately a subset of -- no {@code @id}/{@code @name}/{@code @border}, no
 * {@code borderId} on {@code BossRecord} needed for it. Mirrors {@code BorderSelector}'s parse/
 * resolve split exactly.
 */
public final class BossSelector {

    private BossSelector() {
    }

    private static final SimpleCommandExceptionType UNKNOWN_SELECTOR =
            new SimpleCommandExceptionType(Component.literal("Unknown boss selector"));

    private static final SimpleCommandExceptionType INVALID_INDEX =
            new SimpleCommandExceptionType(Component.literal("Invalid boss index"));

    // ------------------------------------------------------------
    // Parsing
    // ------------------------------------------------------------

    public static BossSelectorResult parse(StringReader reader) throws CommandSyntaxException {
        reader.skipWhitespace();

        // No selector text at all -- matches Border's own explicit no-arg default (@all), not
        // Border's @relevant (Boss has no per-player relevance concept to mirror that with).
        if (!reader.canRead()) {
            return BossSelectorResult.all();
        }

        char c = reader.peek();

        if (Character.isDigit(c)) {
            int index = reader.readInt();
            return BossSelectorResult.position(index);
        }

        if (c == '@') {
            reader.read();
            if (!reader.canRead()) {
                throw UNKNOWN_SELECTOR.createWithContext(reader);
            }

            String token = readToken(reader).toLowerCase();

            return switch (token) {
                case "nearest" -> BossSelectorResult.nearest();
                case "all" -> BossSelectorResult.all();
                case "none" -> BossSelectorResult.none();
                default -> throw UNKNOWN_SELECTOR.createWithContext(reader);
            };
        }

        return BossSelectorResult.all();
    }

    private static String readToken(StringReader reader) {
        StringBuilder sb = new StringBuilder();
        while (reader.canRead() && !Character.isWhitespace(reader.peek())) {
            sb.append(reader.read());
        }
        return sb.toString();
    }

    // ------------------------------------------------------------
    // Resolution
    // ------------------------------------------------------------

    public static List<BossRecord> resolve(BossSelectorResult sel, Player player)
            throws CommandSyntaxException {

        List<BossRecord> all = BossAPI.bosses(player.level())
                .map(BossFixture::all)
                .orElseGet(List::of);

        return switch (sel.mode) {
            case NONE -> List.of();
            case ALL -> all;
            case POSITION -> resolvePosition(all, sel.index);
            case NEAREST -> resolveNearest(all, player);
        };
    }

    private static List<BossRecord> resolvePosition(List<BossRecord> all, int index)
            throws CommandSyntaxException {
        if (index < 0 || index >= all.size()) {
            throw INVALID_INDEX.create();
        }
        return List.of(all.get(index));
    }

    private static List<BossRecord> resolveNearest(List<BossRecord> all, Player player) {
        return nearestTo(all, player.getX(), player.getY(), player.getZ());
    }

    /**
     * The nearest living boss to a point, by each record's own stored {@code position()}, not a live-entity search: the
     * data set is every boss record, so there is nothing to derive from a world scan. A boss that has not appeared yet
     * counts, since its position is known and the player reaches it by the index's route: {@code /boss debug goto} lands
     * at the stored position and the body is built as its chunk loads around the player. A far Keeper's chunk is not
     * loaded until someone comes near, so keeping only {@link BossRecord#materialized()} bosses left {@code @nearest}
     * matching nothing from about level 16 on.
     *
     * <p>Two things keep a record out. A defeated one ({@link BossRecord#alive()} is false once
     * {@code BossAPI.forceDefeat} or a real death runs, and the record stays in the fixture), which would otherwise
     * win while it lies nearest. And one with no position yet ({@link BossRecord#positioned()}), which has nothing to
     * measure from, as {@code /boss debug goto} refuses it. "Usually the path tip" describes the common result: the
     * frontier path's own tip is ordinarily the one boss still alive.
     */
    public static List<BossRecord> nearestTo(List<BossRecord> all, double px, double py, double pz) {
        return all.stream()
                .filter(BossRecord::positioned)
                .filter(BossRecord::alive)
                .min(Comparator.comparingDouble(r -> {
                    var p = r.position();
                    double dx = p.getX() - px;
                    double dy = p.getY() - py;
                    double dz = p.getZ() - pz;
                    return dx * dx + dy * dy + dz * dz;
                }))
                .map(List::of)
                .orElseGet(List::of);
    }
}
