package com.arryn.frontiermode.bosstell.common;

import com.arryn.frontiermode.border.BorderAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

/**
 * What an Amethyst Compass does with its lock, as plain rules over a few facts with no stack and no level: what a
 * refresh does about the enchant it finds, how many enchants a compass has had, what a tap on a pad does, who is shown
 * the lock, where Intuition points, and how long a way out of the End holds.
 *
 * <p>An enchant is one number here and on the stack: {@link #NO_ENCHANT}, Intuition's level from 1 to
 * {@link #MAX_INTUITION}, or {@link #RESONANCE}, which is no level of anything.
 */
// see wiki frontiermode/architecture/special-compass
public final class CompassLogic {

    public static final int NO_ENCHANT = 0;
    public static final int RESONANCE = -1;
    public static final int MAX_INTUITION = 5;

    // Intuition never becomes exact.
    private static final int SMALLEST_RING = 2;

    // How far the End's main island counts from the End's center. Nothing stands at the line: the island's own gateways are
    // 96 blocks out, and one on the outer islands is never nearer than 768.
    private static final int MAIN_ISLAND_REACH = 512;

    // At least about one draw in four lands inside the Border, since the pad is inside it and no ring is wider than its radius.
    // So this many misses in a row mean that the pad itself is not.
    private static final int MAX_DRAWS = 100;

    private CompassLogic() {
    }

    /**
     * How many enchants of Intuition a compass has had. A number outside 1 to {@link #MAX_INTUITION}, which only an admin's
     * edit can give, is the nearest of them.
     *
     * @param enchants the enchants, the first one included
     * @param level    the level of Intuition it was last counted at
     */
    public record EnchantCount(int enchants, int level) {

        public EnchantCount {
            enchants = Math.max(1, Math.min(MAX_INTUITION, enchants));
        }
    }

    /**
     * What {@link #ringRadius} goes by beside the compass and its Keeper.
     *
     * @param blocksPerLevel how far off the pad the closest ring may be, in blocks for each of the Keeper's levels
     * @param steps          the share of the distance to the closest ring that each enchant after the first takes off, the
     *                       second enchant's first
     */
    public record RingNumbers(int blocksPerLevel, List<Double> steps) {

        public RingNumbers {
            if (steps.size() != MAX_INTUITION - 1) {
                throw new IllegalArgumentException("Every enchant after the first has a step, not " + steps);
            }
        }
    }

    /** What a refresh does with a compass's lock. */
    public enum Refresh {
        /** Leaves it, and writes the target of a followed one again. */
        KEEP,
        /** Sets a new lock on the living Keeper at the path tip, for whoever holds the compass. */
        SEARCH,
        /** Keeps the lock on its Keeper, and draws a new point, on the ring for the enchants the compass has had. */
        LEVEL_UP,
        /** Removes it, since the enchant it was made under is gone. */
        GO_BLANK
    }

    /** What a tap on a Keeper's pad does with the compass. */
    public enum Tap {
        LEAVE_ALONE,
        /** Takes any enchant off and locks the compass to that pad's Keeper, for the tapper. */
        RETUNE
    }

    /** What a compass shows the player looking at it. */
    public enum Sight {
        /** It holds no lock. */
        NOTHING,
        /** The lock is the viewer's own. */
        OWN,
        /** The lock is another player's. */
        ANOTHERS
    }

    /**
     * Whether a lock's target is written again and again: every lock but one made under Intuition, whose point only a
     * level-up moves.
     */
    public static boolean isFollowed(int lockedEnchant) {
        return lockedEnchant == NO_ENCHANT || lockedEnchant == RESONANCE;
    }

    /** The number for a stack with this level of Intuition, 0 for none. A level past V counts as V. */
    public static int intuition(int level) {
        return Math.min(level, MAX_INTUITION);
    }

    /**
     * There is no "just enchanted" event, so the enchant the stack has now against the one its lock was made under is what
     * tells. Only a higher level of Intuition than the lock's own, held by the lock's owner while its Keeper lives, keeps
     * that Keeper. Any other difference searches afresh.
     *
     * @param enchant       the enchant the stack has now
     * @param lockedEnchant the enchant its lock was made under, or empty with no lock
     * @param owners        whether the holder is the lock's owner
     * @param keeperAlive   whether the Keeper the compass is locked to lives
     */
    public static Refresh refresh(int enchant, OptionalInt lockedEnchant, boolean owners, boolean keeperAlive) {
        int locked = lockedEnchant.orElse(NO_ENCHANT);
        if (enchant == locked) {
            return Refresh.KEEP;
        }
        if (enchant == NO_ENCHANT) {
            return Refresh.GO_BLANK;
        }
        // A pad lock was made under no enchant, so the first Intuition on one is a search.
        boolean higher = isIntuition(locked) && enchant > locked;
        return higher && owners && keeperAlive ? Refresh.LEVEL_UP : Refresh.SEARCH;
    }

    private static boolean isIntuition(int enchant) {
        return enchant != NO_ENCHANT && enchant != RESONANCE;
    }

    /**
     * The count for a compass that has {@code enchant} now. An enchant counts when it raises the level, and once however far
     * it jumps, so I and then a IV book is two. A lower level can only be a fresh start, and without Intuition there is no
     * count.
     *
     * @param before the count so far, or empty for a compass that has none
     */
    public static Optional<EnchantCount> counted(Optional<EnchantCount> before, int enchant) {
        if (!isIntuition(enchant)) {
            return Optional.empty();
        }
        int level = before.map(EnchantCount::level).orElse(NO_ENCHANT);
        if (enchant == level) {
            return before;
        }
        int had = enchant > level ? before.map(EnchantCount::enchants).orElse(0) : 0;
        return Optional.of(new EnchantCount(had + 1, enchant));
    }

    /**
     * A tap never costs a player their own live lock, nor an enchant of theirs that is about to find its Keeper. Anything
     * else retunes, and another player's compass always does.
     *
     * @param anothers     whether the lock is another player's
     * @param keeperAlive  whether the Keeper the compass is locked to lives, not the one whose pad was tapped
     * @param keeperToFind whether there is a living Keeper at the path tip, its place chosen or not. With none, a search
     *                     still to come has nothing to wait for
     */
    public static Tap tap(int enchant, OptionalInt lockedEnchant, boolean anothers, boolean keeperAlive,
                          boolean keeperToFind) {
        boolean kept = enchant != NO_ENCHANT && !anothers
                && (keeperAlive || keeperToFind && isSearchToCome(enchant, lockedEnchant));
        return kept ? Tap.LEAVE_ALONE : Tap.RETUNE;
    }

    private static boolean isSearchToCome(int enchant, OptionalInt lockedEnchant) {
        return lockedEnchant.isEmpty() || lockedEnchant.getAsInt() != enchant;
    }

    /** @param owner the player who set the lock, or empty with no lock */
    public static Sight sight(Optional<UUID> owner, UUID viewer) {
        return owner.map(id -> id.equals(viewer) ? Sight.OWN : Sight.ANOTHERS).orElse(Sight.NOTHING);
    }

    /**
     * How far from the pad Intuition points: the Border's full radius at the first enchant, and closer by a step with each one
     * after it. The closest ring is half that radius, or so many blocks for each of the Keeper's levels, whichever is smaller.
     * Steps that add up to more than the whole distance stop there. The level of the enchant itself does not count.
     *
     * @param enchants    the enchants the compass has had, 1 to {@link #MAX_INTUITION}
     * @param keeperLevel the Keeper's path position
     */
    public static int ringRadius(int enchants, int keeperLevel, int borderRadius, RingNumbers numbers) {
        double closest = Math.min(borderRadius / 2.0, (double) numbers.blocksPerLevel() * keeperLevel);
        double taken = numbers.steps().stream().limit(enchants - 1).mapToDouble(Double::doubleValue).sum();
        double left = Math.max(0.0, 1.0 - taken);
        return Math.max(SMALLEST_RING, (int) Math.round(closest + left * (borderRadius - closest)));
    }

    /**
     * A point on Intuition's ring around {@code pad} that is inside the Border, so that it never lies in the Wilds. A draw
     * outside it is drawn again, which keeps every point the same distance off, where pulling one in to the line would not.
     * So is one that the cut to a whole block put on the pad itself, as it can on the smallest ring.
     *
     * @param ring the ring's radius, from {@link #ringRadius}
     * @throws IllegalStateException if no point of the ring is inside, which means that the pad is not
     */
    public static BlockPos ringPoint(RandomSource random, BlockPos pad, int ring, BlockPos borderCenter, int borderRadius) {
        // Narrow enough to read as the ring's edge, and for a level-up never to land farther out than the ring before it.
        int inner = ring * 15 / 16;
        for (int draw = 0; draw < MAX_DRAWS; draw++) {
            BlockPos point = BorderAPI.MATH.randomPointInAnnulus(random, pad, inner, ring);
            boolean onPad = point.getX() == pad.getX() && point.getZ() == pad.getZ();
            if (!onPad && BorderAPI.MATH.isInside(borderRadius, point, borderCenter)) {
                return point;
            }
        }
        throw new IllegalStateException("[Compass] ringPoint(): no point " + ring + " blocks from the pad at " + pad
                + " is inside its Border, centered at " + borderCenter + " with radius " + borderRadius);
    }

    /** Whether {@code pos}, in the End, is on the main island and not out among the others. */
    public static boolean isOnMainIsland(BlockPos pos) {
        return BorderAPI.MATH.isInside(MAIN_ISLAND_REACH, pos, BlockPos.ZERO);
    }

    /**
     * Whether a way out of the End that a lock points at is used up: its holder has left the End, or is no longer on
     * the same side of the main island's edge as the way out. A gateway always crosses that line, and a death or the
     * exit portal always leaves the End.
     *
     * @param holderInEnd whether the holder is in the End
     * @param holder      where the holder is
     * @param wayOut      the target, which is in the End
     */
    // see wiki frontiermode/architecture/special-compass § Enchanted in the End
    public static boolean isWayOutUsedUp(boolean holderInEnd, BlockPos holder, BlockPos wayOut) {
        return !holderInEnd || isOnMainIsland(holder) != isOnMainIsland(wayOut);
    }
}
