package com.arryn.frontiermode.keeper;

import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

/**
 * Rolls a pad's shape: the core's side and which kit, if any, stands at each corner. A kit sits flush in the pad's
 * outer corner, and its push moves that corner out past the core, so what is left of the kit stands over the core. It
 * reads no world, so tests roll it with no level.
 */
// see wiki frontiermode/architecture/keeper/pad § Shape: plan, then build
@PlatformBound(reason = "random source")
public final class PadPlanner {

    /** No pad is wider. */
    public static final int MAX_WIDTH = 13;

    public enum Corner { NORTH_WEST, NORTH_EAST, SOUTH_WEST, SOUTH_EAST }

    /**
     * A kit by name, with its size across as it was built, at the north-west corner, and its push: how many blocks it
     * moves the pad's edge out past the core, in x and z alike.
     */
    public record Kit(String name, int xSize, int zSize, int push) {
    }

    /** What a tier rolls: the weights for 0 to 4 posts, and the smallest core. */
    public record Tier(List<Integer> postWeights, int coreMin) {
    }

    public record Placed(Corner corner, Kit kit) {

        private boolean west() {
            return corner == Corner.NORTH_WEST || corner == Corner.SOUTH_WEST;
        }

        private boolean north() {
            return corner == Corner.NORTH_WEST || corner == Corner.NORTH_EAST;
        }
    }

    /** A pad's plan. Each side's reach is counted from the center, so opposite sides may differ. */
    public record Plan(int core, List<Placed> kits) {

        public int west() {
            return core / 2 + largestPush(kits.stream().filter(Placed::west));
        }

        public int east() {
            return core / 2 + largestPush(kits.stream().filter(p -> !p.west()));
        }

        public int north() {
            return core / 2 + largestPush(kits.stream().filter(Placed::north));
        }

        public int south() {
            return core / 2 + largestPush(kits.stream().filter(p -> !p.north()));
        }

        /** The width the pad was built to: the core plus twice the largest push rolled. */
        public int width() {
            return core + 2 * largestPush(kits.stream());
        }

        private static int largestPush(Stream<Placed> placed) {
            return placed.mapToInt(p -> p.kit().push()).max().orElse(0);
        }
    }

    private PadPlanner() {
    }

    /**
     * The core's side: the smallest odd number at least {@code footprint + 1}, never below {@code coreMin} and never
     * above {@link #MAX_WIDTH}.
     */
    public static int coreSide(float footprint, int coreMin) {
        // The tolerance keeps a float's noise from pushing a whole number up to the next one.
        int side = Math.max((int) Math.ceil(footprint + 1.0F - 1.0e-4F), coreMin);
        if (side % 2 == 0) {
            side++;
        }
        return Math.min(side, MAX_WIDTH);
    }

    /** The widest a pad with this core can come out, from any of {@code kits}: the largest push that fits, on both sides. */
    public static int widest(int core, List<Kit> kits) {
        return core + 2 * fitting(core, kits).stream().mapToInt(Kit::push).max().orElse(0);
    }

    /** Whether a pad with this core and {@code kit} on both sides is no wider than {@link #MAX_WIDTH}. */
    public static boolean fits(int core, Kit kit) {
        return core + 2 * kit.push() <= MAX_WIDTH;
    }

    /**
     * Whether {@code kit} reaches the middle row of a core this size at most, in x and in z. Two kits on one pad then
     * share that row at most, whichever two they are.
     */
    public static boolean keepsToItsHalf(int core, Kit kit) {
        int most = (core + 1) / 2 + kit.push();
        return kit.xSize() <= most && kit.zSize() <= most;
    }

    // A kit that would make the pad wider than MAX_WIDTH is left out.
    private static List<Kit> fitting(int core, List<Kit> kits) {
        return kits.stream().filter(kit -> fits(core, kit)).toList();
    }

    public static Plan plan(int core, Tier tier, List<Kit> bank, RandomSource random) {
        List<Kit> fitting = fitting(core, bank);
        int posts = rollPosts(tier.postWeights(), random);

        List<Corner> corners = new ArrayList<>(List.of(Corner.values()));
        for (int i = corners.size() - 1; i > 0; i--) {
            Collections.swap(corners, i, random.nextInt(i + 1));
        }
        List<Placed> placed = new ArrayList<>();
        if (!fitting.isEmpty()) {
            for (Corner corner : corners.subList(0, posts)) {
                placed.add(new Placed(corner, fitting.get(random.nextInt(fitting.size()))));
            }
        }
        return new Plan(core, List.copyOf(placed));
    }

    private static int rollPosts(List<Integer> weights, RandomSource random) {
        int total = weights.stream().mapToInt(Integer::intValue).sum();
        if (total <= 0) {
            throw new IllegalStateException("A pad tier needs a post weight above 0: " + weights);
        }
        int roll = random.nextInt(total);
        int posts = 0;
        while (roll >= weights.get(posts)) {
            roll -= weights.get(posts);
            posts++;
        }
        return posts;
    }
}
