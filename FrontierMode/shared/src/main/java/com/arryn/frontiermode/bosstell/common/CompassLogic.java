package com.arryn.frontiermode.bosstell.common;

import com.arryn.frontiermode.border.BorderAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

/**
 * What an Amethyst Compass does with its lock, as plain rules over a few facts with no stack and no level
 * (special-compass.md): what a refresh does about the enchant it finds, what a tap on a pad does, who is shown the lock,
 * where Intuition points, and how long a way out of the End holds.
 *
 * <p>An enchant is one number here and on the stack: {@link #NO_ENCHANT}, Intuition's level from 1 to
 * {@link #MAX_INTUITION}, or {@link #RESONANCE}, which is no level of anything.
 */
public final class CompassLogic {

    public static final int NO_ENCHANT = 0;
    public static final int RESONANCE = -1;
    public static final int MAX_INTUITION = 5;

    // Intuition never becomes exact.
    private static final int SMALLEST_RING = 2;

    // How far the End's main island counts from the End's center. Nothing stands at the line: the island's own gateways are
    // 96 blocks out, and one on the outer islands is never nearer than 768.
    private static final int MAIN_ISLAND_REACH = 512;

    // Part of the ring always lies inside the Border, about a third of it at least, so this many misses in a row mean that
    // the pad itself does not.
    private static final int MAX_DRAWS = 100;

    private CompassLogic() {
    }

    /** What a refresh does with a compass's lock. */
    public enum Refresh {
        /** Leaves it, and writes the target of a followed one again. */
        KEEP,
        /** Sets a new lock on the living Keeper at the path tip, for whoever holds the compass. */
        SEARCH,
        /** Keeps the lock on its Keeper, and draws a new point on a smaller ring. */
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
     * The levels a lock has gained on its Keeper after a level-up from {@code lockedEnchant} to {@code enchant}. They are
     * read off the enchant: a higher book, or two turns at the anvil between refreshes, gains more than one.
     */
    public static int levelsGained(int before, int lockedEnchant, int enchant) {
        return before + enchant - lockedEnchant;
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
     * How far from the pad Intuition points in a Border of {@code borderRadius}: half its radius at the search, halved again
     * by each level gained since on the same Keeper. The level of the enchant itself does not count.
     */
    public static int ringRadius(int levelsGained, int borderRadius) {
        return Math.max(SMALLEST_RING, borderRadius >> (levelsGained + 1));
    }

    /**
     * A point on Intuition's ring around {@code pad} that is inside the Border, so that it never lies in the Wilds. A draw
     * outside it is drawn again, which keeps every point the same distance off, where pulling one in to the line would not.
     * So is one that the cut to a whole block put on the pad itself, as it can on the smallest ring.
     *
     * @throws IllegalStateException if no point of the ring is inside, which means that the pad is not
     */
    public static BlockPos ringPoint(RandomSource random, BlockPos pad, int levelsGained, BlockPos borderCenter,
                                     int borderRadius) {
        int outer = ringRadius(levelsGained, borderRadius);
        int inner = outer * 7 / 8;
        for (int draw = 0; draw < MAX_DRAWS; draw++) {
            BlockPos point = BorderAPI.MATH.randomPointInAnnulus(random, pad, inner, outer);
            boolean onPad = point.getX() == pad.getX() && point.getZ() == pad.getZ();
            if (!onPad && BorderAPI.MATH.isInside(borderRadius, point, borderCenter)) {
                return point;
            }
        }
        throw new IllegalStateException("[Compass] ringPoint(): no point " + outer + " blocks from the pad at " + pad
                + " is inside its Border, centered at " + borderCenter + " with radius " + borderRadius);
    }

    /** Whether {@code pos}, in the End, is on the main island and not out among the others. */
    public static boolean isOnMainIsland(BlockPos pos) {
        return BorderAPI.MATH.isInside(MAIN_ISLAND_REACH, pos, BlockPos.ZERO);
    }

    /**
     * Whether a way out of the End that a lock points at is used up (special-compass.md § Enchanted in the End): its holder
     * has left the End, or is no longer on the same side of the main island's edge as the way out. A gateway always crosses
     * that line, and a death or the exit portal always leaves the End.
     *
     * @param holderInEnd whether the holder is in the End
     * @param holder      where the holder is
     * @param wayOut      the target, which is in the End
     */
    public static boolean isWayOutUsedUp(boolean holderInEnd, BlockPos holder, BlockPos wayOut) {
        return !holderInEnd || isOnMainIsland(holder) != isOnMainIsland(wayOut);
    }
}
