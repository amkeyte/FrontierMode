package com.arryn.frontiermode.border.server.commands;

import com.arryn.frontiermode.border.common.fixture.Border;
import com.arryn.frontiermode.border.common.fixture.BordersCrudFacet;
import com.arryn.frontiermode.border.BorderAPI;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Parses a Border selector and finds the Borders it means: a number from {@code /border info}, {@code @containing},
 * {@code @coord <x> <y> <z>}, {@code @all}, {@code @relevant}, {@code @nearest} or {@code @none}. Anything that starts
 * with neither a digit nor {@code @} reads as {@code @relevant}.
 */
// see wiki frontiermode/architecture/border/code-map § Commands and client surface
public final class BorderSelector {

    private BorderSelector() {
    }

    private static final SimpleCommandExceptionType UNKNOWN_SELECTOR = new SimpleCommandExceptionType(Component.literal("Unknown border selector"));

    private static final SimpleCommandExceptionType INVALID_INDEX = new SimpleCommandExceptionType(Component.literal("Invalid border index"));

    private static final SimpleCommandExceptionType COORD_ERROR = new SimpleCommandExceptionType(Component.literal("Usage: @coord <x> <y> <z>"));

    // ------------------------------------------------------------
    // Parsing
    // ------------------------------------------------------------

    public static BorderSelectorResult parse(StringReader reader) throws CommandSyntaxException {
        reader.skipWhitespace();

        if (!reader.canRead()) {
            return BorderSelectorResult.relevant();
        }

        char c = reader.peek();

        if (Character.isDigit(c)) {
            int index = reader.readInt();
            return BorderSelectorResult.index(index);
        }

        if (c == '@') {
            reader.read();
            if (!reader.canRead()) {
                throw UNKNOWN_SELECTOR.createWithContext(reader);
            }

            String token = readToken(reader).toLowerCase();

            return switch (token) {
                case "containing" -> BorderSelectorResult.inside();
                case "coord" -> BorderSelectorResult.coord(parseBlockPos(reader));
                case "all" -> BorderSelectorResult.all();
                case "relevant" -> BorderSelectorResult.relevant();
                case "nearest" -> BorderSelectorResult.nearest();
                case "none" -> BorderSelectorResult.none();
                default -> throw UNKNOWN_SELECTOR.createWithContext(reader);
            };
        }

        return BorderSelectorResult.relevant();
    }

    private static String readToken(StringReader reader) {
        StringBuilder sb = new StringBuilder();
        while (reader.canRead() && !Character.isWhitespace(reader.peek())) {
            sb.append(reader.read());
        }
        return sb.toString();
    }

    private static BlockPos parseBlockPos(StringReader reader) throws CommandSyntaxException {
        reader.skipWhitespace();
        if (!reader.canRead()) throw COORD_ERROR.createWithContext(reader);
        int x = reader.readInt();

        reader.skipWhitespace();
        if (!reader.canRead()) throw COORD_ERROR.createWithContext(reader);
        int y = reader.readInt();

        reader.skipWhitespace();
        if (!reader.canRead()) throw COORD_ERROR.createWithContext(reader);
        int z = reader.readInt();

        return new BlockPos(x, y, z);
    }

    // ------------------------------------------------------------
    // Resolution
    // ------------------------------------------------------------

    public static List<Border> resolve(BorderSelectorResult sel, Player player) throws CommandSyntaxException {

        Level level = player.level();
        List<Border> borders =
                BorderAPI.CRUD(level)
                        .map(BordersCrudFacet::all)
                        .orElseGet(List::of);

        return switch (sel.mode) {
            case NONE -> List.of();
            case ALL -> resolveAll(level);
            case INDEX -> resolveIndex(borders, sel.index);
            case INSIDE -> resolveInside(player);
            case COORD -> resolveCoord(level, sel.coord);
            case RELEVANT -> resolveRelevant(player);
            case NEAREST -> resolveNearest(borders, player);
        };
    }

    /**
     * The Border whose center is nearest the player. Not {@code @relevant}, which goes by layer first and by distance
     * only to break a tie.
     */
    private static List<Border> resolveNearest(List<Border> borders, Player player) {
        double px = player.getX();
        double py = player.getY();
        double pz = player.getZ();

        return borders.stream()
                .min(Comparator.comparingDouble(b -> {
                    BlockPos c = b.center();
                    double dx = c.getX() - px;
                    double dy = c.getY() - py;
                    double dz = c.getZ() - pz;
                    return dx * dx + dy * dy + dz * dz;
                }))
                .map(List::of)
                .orElseGet(List::of);
    }

    private static List<Border> resolveIndex(List<Border> borders, int index) throws CommandSyntaxException {

        if (index < 0 || index >= borders.size()) {
            throw INVALID_INDEX.create();
        }
        return List.of(borders.get(index));
    }

    private static List<Border> resolveAll(Level level) {
        return BorderAPI.CRUD(level)
                        .map(BordersCrudFacet::all)
                        .orElseGet(List::of);
    }

    private static List<Border> resolveInside(Player player) {
        return BorderAPI.bordersContaining(player.level(), player.blockPosition()).stream().toList();
    }

    private static List<Border> resolveCoord(Level level, BlockPos coord) {
        return BorderAPI.bordersContaining(level, coord).stream().toList();
    }

    private static List<Border> resolveRelevant(Player player) {
        // Empty is a real answer: no Border in this level, or a player who has not ticked since logging in.
        return BorderAPI.getRelevant(player).stream().toList();
    }

    /** The one Border {@code sel} means. None, or more than one, is a command error. */
    public static Border resolveSingle(BorderSelectorResult sel, Player player) throws CommandSyntaxException {

        List<Border> resolved = resolve(sel, player);

        if (resolved.isEmpty()) {
            throw new SimpleCommandExceptionType(Component.literal("Selector resolved to no borders.")).create();
        }

        if (resolved.size() > 1) {
            throw new SimpleCommandExceptionType(Component.literal("Selector resolved to multiple borders (" + resolved.size() + "). Exactly one is required.")).create();
        }

        return resolved.get(0);
    }

    /** The Border {@code sel} means, or empty for none. More than one is a command error. */
    public static Optional<Border> resolveOptional(BorderSelectorResult sel, Player player) throws CommandSyntaxException {

        List<Border> resolved = resolve(sel, player);

        if (resolved.size() > 1) {
            throw new SimpleCommandExceptionType(Component.literal("Selector resolved to multiple borders (" + resolved.size() + "). At most one is allowed.")).create();
        }

        return resolved.stream().findFirst();
    }
}
