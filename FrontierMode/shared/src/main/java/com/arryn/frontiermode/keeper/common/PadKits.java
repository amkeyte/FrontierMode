package com.arryn.frontiermode.keeper.common;

import com.arryn.frontiermode.keeper.PadPlanner;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.Reader;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Function;

/**
 * The pad file, read and checked: every tier, its banks, and each kit with its push. The whole file is checked
 * whichever Keeper it is read for, so a mistake at level 20 shows with the first Keeper of a new world. One is a
 * programming error and throws, naming the tier, the bank and the kit.
 *
 * <p>Plain logic that is handed each kit's size, so tests read a file with no game.
 */
// see wiki frontiermode/architecture/keeper/pad § The pad file
public record PadKits(List<Tier> tiers) {

    /** The tier of path position 20. */
    public static final String LEVEL_20 = "level20";
    /** The tier of every other milestone Keeper. */
    public static final String MILESTONE = "milestone";

    private static final String FROM_POSITION = "fromPosition";
    private static final String POSTS = "posts";
    private static final String CORE_MIN = "coreMin";
    private static final String BANKS = "banks";

    // The tiers a Keeper takes by its path position have a fromPosition, and the two above do not.
    private static final List<String> NAMED_TIER_FIELDS = List.of(POSTS, CORE_MIN, BANKS);
    private static final List<String> PATH_TIER_FIELDS = List.of(FROM_POSITION, POSTS, CORE_MIN, BANKS);

    // The weights for 0, 1, 2, 3 and 4 posts.
    private static final int POST_WEIGHTS = 5;

    private static final int SMALLEST_CORE = 3;

    /** How many blocks a kit is across, as it was built, at the north-west corner. */
    public record Size(int x, int z) {
    }

    /** A set of kits in one style. */
    public record Bank(String name, List<PadPlanner.Kit> kits) {
    }

    /** A stretch of the path, with the path position it starts at, what it rolls, and its banks. */
    public record Tier(String name, OptionalInt fromPosition, PadPlanner.Tier roll, List<Bank> banks) {

        /** The kits of every bank together. */
        public List<PadPlanner.Kit> kits() {
            return banks.stream().flatMap(bank -> bank.kits().stream()).toList();
        }
    }

    /**
     * Reads the file and checks all of it.
     *
     * @param sizes the size of the kit with a name, empty if it has no structure file
     * @throws IllegalStateException if anything in it is wrong
     */
    public static PadKits read(Reader json, Function<String, Optional<Size>> sizes) {
        JsonElement root;
        try {
            root = JsonParser.parseReader(json);
        } catch (JsonParseException e) {
            throw new IllegalStateException("The pad file is not readable JSON: " + e.getMessage(), e);
        }

        List<Tier> tiers = new ArrayList<>();
        for (Map.Entry<String, JsonElement> tier : object(root, "the file").entrySet()) {
            tiers.add(readTier(tier.getKey(), tier.getValue(), sizes));
        }
        for (String name : List.of(MILESTONE, LEVEL_20)) {
            if (tiers.stream().noneMatch(tier -> tier.name().equals(name))) {
                throw fault("the file", "has no tier '" + name + "'");
            }
        }
        if (tiers.stream().noneMatch(tier -> tier.fromPosition().equals(OptionalInt.of(1)))) {
            throw fault("the file", "has no tier from path position 1");
        }
        return new PadKits(List.copyOf(tiers));
    }

    private static Tier readTier(String name, JsonElement json, Function<String, Optional<Size>> sizes) {
        String where = "tier '" + name + "'";
        JsonObject tier = object(json, where);
        List<String> fields = name.equals(MILESTONE) || name.equals(LEVEL_20) ? NAMED_TIER_FIELDS : PATH_TIER_FIELDS;
        for (String field : fields) {
            if (!tier.has(field)) {
                throw fault(where, "has no '" + field + "'");
            }
        }
        for (String field : tier.keySet()) {
            if (!fields.contains(field)) {
                throw fault(where, "has an unknown field '" + field + "'");
            }
        }

        OptionalInt fromPosition = tier.has(FROM_POSITION)
                ? OptionalInt.of(whole(tier.get(FROM_POSITION), where + ", '" + FROM_POSITION + "'"))
                : OptionalInt.empty();
        int coreMin = whole(tier.get(CORE_MIN), where + ", '" + CORE_MIN + "'");
        if (coreMin % 2 == 0 || coreMin < SMALLEST_CORE || coreMin > PadPlanner.MAX_WIDTH) {
            throw fault(where, "has a '" + CORE_MIN + "' of " + coreMin + ", not an odd number from " + SMALLEST_CORE
                    + " to " + PadPlanner.MAX_WIDTH);
        }
        return new Tier(name, fromPosition, new PadPlanner.Tier(readPosts(tier.get(POSTS), where), coreMin),
                readBanks(tier.get(BANKS), where, coreMin, sizes));
    }

    private static List<Integer> readPosts(JsonElement json, String tier) {
        String where = tier + ", '" + POSTS + "'";
        if (!(json instanceof JsonArray array) || array.size() != POST_WEIGHTS) {
            throw fault(where, "is not a list of " + POST_WEIGHTS + " weights: " + json);
        }
        List<Integer> weights = new ArrayList<>();
        for (JsonElement element : array) {
            int weight = whole(element, where);
            if (weight < 0) {
                throw fault(where, "has a weight below 0: " + json);
            }
            weights.add(weight);
        }
        if (weights.stream().allMatch(weight -> weight == 0)) {
            throw fault(where, "has no weight above 0");
        }
        return List.copyOf(weights);
    }

    private static List<Bank> readBanks(JsonElement json, String tier, int coreMin,
                                        Function<String, Optional<Size>> sizes) {
        List<Bank> banks = new ArrayList<>();
        for (Map.Entry<String, JsonElement> bank : object(json, tier + ", '" + BANKS + "'").entrySet()) {
            String where = tier + ", bank '" + bank.getKey() + "'";
            List<PadPlanner.Kit> kits = new ArrayList<>();
            for (Map.Entry<String, JsonElement> kit : object(bank.getValue(), where).entrySet()) {
                kits.add(readKit(kit.getKey(), kit.getValue(), where + ", kit '" + kit.getKey() + "'", coreMin, sizes));
            }
            if (kits.isEmpty()) {
                throw fault(where, "has no kit");
            }
            banks.add(new Bank(bank.getKey(), List.copyOf(kits)));
        }
        if (banks.isEmpty()) {
            throw fault(tier, "has no bank");
        }
        return List.copyOf(banks);
    }

    // Checked at the tier's smallest core: on a larger one a kit only stays farther from the middle row.
    private static PadPlanner.Kit readKit(String name, JsonElement json, String where, int coreMin,
                                          Function<String, Optional<Size>> sizes) {
        int push = whole(json, where);
        if (push < 0) {
            throw fault(where, "has a push below 0: " + push);
        }
        Size size = sizes.apply(name).orElseThrow(() -> fault(where, "has no structure file"));
        PadPlanner.Kit kit = new PadPlanner.Kit(name, size.x(), size.z(), push);
        if (!PadPlanner.keepsToItsHalf(coreMin, kit)) {
            throw fault(where, "is " + size.x() + " x " + size.z() + " with a push of " + push
                    + ", which passes the middle row of a core of " + coreMin);
        }
        if (!PadPlanner.fits(coreMin, kit)) {
            throw fault(where, "has a push of " + push + ", which makes a pad with a core of " + coreMin
                    + " wider than " + PadPlanner.MAX_WIDTH);
        }
        return kit;
    }

    private static JsonObject object(JsonElement json, String where) {
        if (!(json instanceof JsonObject object)) {
            throw fault(where, "is not an object: " + json);
        }
        return object;
    }

    private static int whole(JsonElement json, String where) {
        if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isNumber()) {
            try {
                return new BigDecimal(json.getAsString()).intValueExact();
            } catch (ArithmeticException | NumberFormatException e) {
                // Falls through: a fraction, or a number no int holds.
            }
        }
        throw fault(where, "is not a whole number: " + json);
    }

    private static IllegalStateException fault(String where, String what) {
        return new IllegalStateException("The pad file is wrong: " + where + " " + what);
    }
}
