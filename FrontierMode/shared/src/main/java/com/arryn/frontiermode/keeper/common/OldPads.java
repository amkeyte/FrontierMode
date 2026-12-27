package com.arryn.frontiermode.keeper.common;

import com.arryn.frontiermode.keeper.common.fixture.PadRecord;
import net.minecraft.core.BlockPos;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The pads already built, as one new Keeper's search sees them: which one it takes over, and which spots are too near
 * one to build beside. It reads the pad records and no ground, so tests ask it with no level.
 *
 * @param pads         every pad built
 * @param living       the positions of the living Keepers
 * @param ruledOut     the centers of the pads this search has found built over
 * @param borderCenter the center of the Keeper's home Border
 * @param farEdge      the far edge of the Keeper's ring in that Border
 * @param range        how far from its anchor the Keeper looks
 * @param milestone    whether it is a milestone Keeper, which always gets a new pad
 * @param core         the side of the core its own pad would have
 * @param widest       the side of the widest pad it could roll
 */
// see wiki frontiermode/architecture/keeper/creation § An old pad in reach, § Placement
public record OldPads(List<PadRecord> pads, Collection<BlockPos> living, Set<BlockPos> ruledOut, BlockPos borderCenter,
                      int farEdge, int range, boolean milestone, int core, int widest) {

    /** Whether a pad suits a Keeper. Its posts do not count, since they are rolled and a Keeper passes through them. */
    public static boolean fits(PadRecord pad, boolean milestone, int core) {
        return !milestone && pad.core() >= core;
    }

    /** The pad the Keeper takes with its anchor at {@code anchor}: the nearest within range that it can take. */
    public Optional<PadRecord> inReachOf(BlockPos anchor) {
        return pads.stream()
                .filter(pad -> distanceSq(pad.center(), anchor) <= (long) range * range && canTake(pad))
                .min(Comparator.comparingLong(pad -> distanceSq(pad.center(), anchor)));
    }

    /** Whether the Keeper can take the pad centered at {@code center}, as far as the records tell. */
    public boolean canTake(BlockPos center) {
        return pads.stream().anyMatch(pad -> pad.center().equals(center) && canTake(pad));
    }

    private boolean canTake(PadRecord pad) {
        return fits(pad, milestone, core)
                && living.stream().noneMatch(position -> isOver(pad, position))
                && distanceSq(pad.center(), borderCenter) <= (long) farEdge * farEdge
                && !ruledOut.contains(pad.center());
    }

    /**
     * Whether a new pad at {@code spot} could touch an old one: the widest one this Keeper could roll, with a block to
     * spare around it, meets an old pad's box. Not where the Keeper would take an old pad, since nothing is built there.
     */
    public boolean crowded(BlockPos spot) {
        int reach = widest / 2 + 1;
        return pads.stream().anyMatch(pad ->
                spot.getX() + reach >= pad.min().getX() && spot.getX() - reach <= pad.max().getX()
                        && spot.getZ() + reach >= pad.min().getZ() && spot.getZ() - reach <= pad.max().getZ())
                && inReachOf(spot).isEmpty();
    }

    private static boolean isOver(PadRecord pad, BlockPos position) {
        return position.getX() >= pad.min().getX() && position.getX() <= pad.max().getX()
                && position.getZ() >= pad.min().getZ() && position.getZ() <= pad.max().getZ();
    }

    private static long distanceSq(BlockPos a, BlockPos b) {
        long dx = a.getX() - b.getX();
        long dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }
}
