package com.arryn.frontiermode.keeper;

import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.border.common.fixture.Border;
import com.arryn.frontiermode.keeper.common.PlacementSearch;
import com.arryn.frontiermode.siting.SitingAPI;
import com.arryn.satchel.common.monitor.Measure;
import com.arryn.satchel.common.util.Ids;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import java.util.Optional;

/**
 * Where a Keeper goes (wiki/frontiermode/architecture/keeper.md § Placement): the annulus the candidates are
 * sampled in (its two edges are Siting's, {@link SitingAPI#keeperInnerRadius} and
 * {@link SitingAPI#keeperOuterRadius}), the snap to a chunk center, the fixed-height fallback, and the call to Siting
 * that scores each candidate. {@link KeeperPlacement#searchStep} reads one candidate a call and is called by {@link KeeperKind#positionReady} only
 * once the home Border's pregeneration is ready.
 */
public final class KeeperPlacement {

    // Border Pregeneration: how many candidate chunk-center positions the search scores
    // before picking a winner -- a tuning number, not tuned against play and not settled by
    // border-pregeneration.md itself. 20, not 5: with 5 independent random draws a radius-32
    // (3209-chunk) border could score every candidate hazardous and fall back to placing a
    // boss at the world floor -- 5 draws isn't enough coverage once a disk gets that large, and
    // a heightmap + block-state lookup is cheap enough (this only runs once per boss) that 20
    // is effectively free insurance. The search reads one a tick, so it takes this many ticks.
    private static final int POSITION_CANDIDATES = 20;

    // Y used when every candidate scores hazardous -- see winner()'s fallback branch.
    private static final int FALLBACK_Y = 64;

    // Each tick's read, a line of its own in the monitor's report (Code Conventions, Measure goes around a loop).
    private static final Measure PAD_SEARCH = Measure.named("frontiermode:pad search");

    // How many times a candidate that lands in a chunk this search already scored is drawn again. A draw is arithmetic and
    // reads nothing, so it costs nothing. The bound is what lets a Border with fewer chunks than candidates still finish.
    private static final int MAX_REDRAWS = 8;

    private KeeperPlacement() {
    }

    /**
     * One step of the pad search -- called only once the whole target {@code border}'s disk is already pregenerated.
     * Samples one chunk-center candidate within {@code border}'s disk, resolves its real ground Y through
     * {@link SitingAPI#groundAt} (the terrain is generated, and the read loads the candidate's chunk from disk), scores it
     * with Siting's flatness and hazard scores, and offers it to {@code search}. Answers empty until the last of
     * {@value KeeperPlacement#POSITION_CANDIDATES} candidates is read, then the winning full position (X, resolved Y, Z) -- already
     * validated, nothing left for materialization to check. One candidate a call, because a load waits in the game's
     * queue behind the chunks the Land Builder has on order for other Borders, and twenty of them in one tick could hold
     * the server for the sum of those waits.
     *
     * <p>Robustness: no NPE is possible, since {@code bestAny} is only read after twenty offers. A candidate in a chunk the
     * search already scored is drawn again, up to {@value KeeperPlacement#MAX_REDRAWS} times. The randomness is the level's own.
     */
    public static Optional<BlockPos> searchStep(Level level, Border border, PlacementSearch<BlockPos> search) {
        PAD_SEARCH.run(() -> readOne(level, border, search));
        PAD_SEARCH.count(1);

        if (search.read() < POSITION_CANDIDATES) {
            return Optional.empty();
        }
        return Optional.of(winner(border, search));
    }

    private static void readOne(Level level, Border border, PlacementSearch<BlockPos> search) {
        // Each new Border centers on this Keeper's home, so a Keeper near the middle barely moves the next center and
        // successive Borders would nest instead of the path crawling outward: candidates come from an outer ring. It
        // stops short of the edge so that a pad does not sit across the Border's line.
        int innerRadius = SitingAPI.keeperInnerRadius(border.radius());
        int outerRadius = SitingAPI.keeperOuterRadius(border.radius());

        RandomSource random = level.getRandom();
        BlockPos chunkCenter = null;
        for (int draw = 0; draw <= MAX_REDRAWS; draw++) {
            BlockPos sample = BorderAPI.MATH.randomPointInAnnulus(random, border.center(), innerRadius, outerRadius);
            chunkCenter = chunkCenterOf(sample);
            // snapping to a chunk center can move a candidate up to ~11 blocks, past the ring's far edge or,
            // on a tiny border (an admin-made one can be a chunk or less across), outside the border
            // entirely. Keep the unsnapped sample -- already inside the annulus -- when the snap would
            // pass the far edge.
            if (BorderAPI.MATH.distanceOutside(chunkCenter, border.center(), outerRadius) > 0) {
                chunkCenter = sample;
            }
            // A chunk this search already scored is drawn again, up to MAX_REDRAWS times, so twenty reads are twenty chunks
            // where the Border has them; the last draw is kept either way.
            if (search.isNew(ChunkPos.asLong(chunkCenter.getX() >> 4, chunkCenter.getZ() >> 4))) {
                break;
            }
        }
        // The whole border disk is pregenerated by now (this method only runs once
        // BorderAPI.isPregenReady() has passed), but its chunks are not kept loaded: groundAt loads the
        // candidate's chunk from disk before reading it.
        BlockPos ground = SitingAPI.groundAt(level, chunkCenter);

        double hazard = SitingAPI.hazardScore(level, ground);
        double score = SitingAPI.flatnessScore(level, ground) - hazard;

        // A disqualifying hazard (fluid, world-floor void, or no solid footing -- see
        // SitingAPI.hazardScore's own doc) never wins a real spot, no matter how it scores -- an empty
        // column reads back as artificially flat (every sample lands on the same "nothing
        // found" sentinel height, so neighbor deltas are all zero), which would otherwise let a
        // hazardous candidate win outright and land a boss at y=0 in open space.
        search.offer(ground, score, hazard < 1.0);
    }

    private static BlockPos winner(Border border, PlacementSearch<BlockPos> search) {
        Optional<BlockPos> bestSafe = search.bestSafe();
        if (bestSafe.isPresent()) {
            return bestSafe.get();
        }

        // Every one of POSITION_CANDIDATES came back disqualified -- genuinely bad luck, or this
        // border's disk is thinner on safe ground than usual. Returning the best one (rather than
        // throwing) keeps the "always answers a position" contract, but it's
        // loud on purpose -- a boss placed from this branch is placed somewhere hazardous, and
        // that belongs in the log the moment it happens, not discovered later by someone
        // teleporting out to an empty location.
        // the best-scoring hazardous column is often the void sentinel (y = world floor),
        // which reads as perfectly flat -- placing there dropped a boss into the void. Keep the
        // chosen X/Z but pin Y to a fixed height instead: it may end up in the ground or floating
        // over water, but it is never the void, and it is loud in the log so a real occurrence
        // gets looked at rather than breaking the game loop.
        BlockPos bestAny = search.bestAny();
        BlockPos fallback = new BlockPos(bestAny.getX(), FALLBACK_Y, bestAny.getZ());
        OUT.warn("[Keeper] searchStep(): all " + POSITION_CANDIDATES + " candidates for border "
                + Ids.shortId(border.id()) + " scored hazardous -- placing at " + fallback.getX() + ", "
                + fallback.getY() + ", " + fallback.getZ() + " anyway (fixed-height fallback; best"
                + " candidate read y=" + bestAny.getY() + ").");
        return fallback;
    }

    private static BlockPos chunkCenterOf(BlockPos pos) {
        int chunkX = pos.getX() >> 4;
        int chunkZ = pos.getZ() >> 4;
        return new BlockPos(chunkX * 16 + 8, pos.getY(), chunkZ * 16 + 8);
    }
}
