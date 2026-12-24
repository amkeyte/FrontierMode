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
 * and where Intuition points.
 *
 * <p>An enchant is one number here and on the stack: {@link #NO_ENCHANT}, Intuition's level from 1 to 3, or
 * {@link #RESONANCE}.
 */
public final class CompassLogic {

    public static final int NO_ENCHANT = 0;
    public static final int RESONANCE = 4;

    // The share of the Border's radius that Intuition I, II and III point off by, as what the radius is divided by.
    private static final int[] RING_DIVISOR = {1, 2, 4};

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
     * Whether a lock's target is written again and again: every lock but one made under Intuition, whose point is drawn
     * once and never moves.
     */
    public static boolean isFollowed(int lockedEnchant) {
        return lockedEnchant == NO_ENCHANT || lockedEnchant == RESONANCE;
    }

    /**
     * There is no "just enchanted" event, so the enchant the stack has now against the one its lock was made under is what
     * tells.
     *
     * @param enchant       the enchant the stack has now
     * @param lockedEnchant the enchant its lock was made under, or empty with no lock
     */
    public static Refresh refresh(int enchant, OptionalInt lockedEnchant) {
        if (enchant != NO_ENCHANT) {
            return isSearchToCome(enchant, lockedEnchant) ? Refresh.SEARCH : Refresh.KEEP;
        }
        return lockedEnchant.orElse(NO_ENCHANT) == NO_ENCHANT ? Refresh.KEEP : Refresh.GO_BLANK;
    }

    /**
     * A tap never costs a player their own live lock, nor an enchant of theirs that has not searched yet. Anything else
     * retunes, and another player's compass always does.
     *
     * @param anothers    whether the lock is another player's
     * @param keeperAlive whether the Keeper the compass is locked to lives, not the one whose pad was tapped
     */
    public static Tap tap(int enchant, OptionalInt lockedEnchant, boolean anothers, boolean keeperAlive) {
        boolean kept = enchant != NO_ENCHANT && !anothers
                && (keeperAlive || isSearchToCome(enchant, lockedEnchant));
        return kept ? Tap.LEAVE_ALONE : Tap.RETUNE;
    }

    private static boolean isSearchToCome(int enchant, OptionalInt lockedEnchant) {
        return lockedEnchant.isEmpty() || lockedEnchant.getAsInt() != enchant;
    }

    /** @param owner the player who set the lock, or empty with no lock */
    public static Sight sight(Optional<UUID> owner, UUID viewer) {
        return owner.map(id -> id.equals(viewer) ? Sight.OWN : Sight.ANOTHERS).orElse(Sight.NOTHING);
    }

    /** How far from the pad Intuition points at {@code level}, 1 to 3, in a Border of {@code borderRadius}. */
    public static int ringRadius(int level, int borderRadius) {
        return borderRadius / RING_DIVISOR[level - 1];
    }

    /**
     * A point on Intuition's ring around {@code pad} that is inside the Border, so that it never lies in the Wilds. A draw
     * outside it is drawn again, which keeps every point the same distance off, where pulling one in to the line would not.
     *
     * @throws IllegalStateException if no point of the ring is inside, which means that the pad is not
     */
    public static BlockPos ringPoint(RandomSource random, BlockPos pad, int level, BlockPos borderCenter,
                                     int borderRadius) {
        int outer = ringRadius(level, borderRadius);
        int inner = outer * 7 / 8;
        for (int draw = 0; draw < MAX_DRAWS; draw++) {
            BlockPos point = BorderAPI.MATH.randomPointInAnnulus(random, pad, inner, outer);
            if (BorderAPI.MATH.isInside(borderRadius, point, borderCenter)) {
                return point;
            }
        }
        throw new IllegalStateException("[Compass] ringPoint(): no point " + outer + " blocks from the pad at " + pad
                + " is inside its Border, centered at " + borderCenter + " with radius " + borderRadius);
    }
}
