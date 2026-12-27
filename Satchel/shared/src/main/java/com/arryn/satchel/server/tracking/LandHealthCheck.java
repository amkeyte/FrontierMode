package com.arryn.satchel.server.tracking;

import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.config.JigPolicies;
import com.arryn.satchel.common.jig.guts.LogicalFoundation;
import com.arryn.satchel.common.jig.guts.ScopeInfo;
import com.arryn.satchel.common.jig.guts.ScopeInfoImpl;
import com.arryn.satchel.common.jig.level.LevelScope;
import com.arryn.satchel.common.land.LandProgress;
import com.arryn.satchel.common.land.LandRequest;
import com.arryn.satchel.common.land.LandRules;
import com.arryn.satchel.common.lifecycle.SatchelEventBus;
import com.arryn.satchel.common.platform.PlatformBound;
import com.arryn.satchel.common.tracking.SatchelHealth;
import com.arryn.satchel.common.trinket.Order;
import com.arryn.satchel.common.trinket.Ticking;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Runs the land builder once per world, in the Overworld: a request for land that is there already, one cancelled
 * straight away, and a real order for four chunks a fixed distance from the spawn, which the first run in a world
 * builds and later ones load. How fast land is built and whether the clutch holds are judged in play.
 */
@PlatformBound(reason = "health-probe")
public final class LandHealthCheck {

    private LandHealthCheck() {}

    private static final String MODULE = "satchel_health";

    /** How far from the spawn the ordered chunks are, in chunks: well outside what the spawn area keeps loaded. */
    private static final int FAR = 128;

    /** Ticks allowed for the spawn area to load, for a request to be answered, for land to be built, and to unload. */
    private static final int SPAWN_WITHIN = 200;
    private static final int ANSWER_WITHIN = 200;
    private static final int BUILT_WITHIN = 2400;
    private static final int UNLOADED_WITHIN = 600;

    /** A player nearer than this, in chunks, may be what keeps the land loaded. The largest view distance is 32. */
    private static final int PLAYER_NEAR = 36;

    /** Contributes the check to the server's level host. */
    public static void register() {
        Satchel.contributeLevelTrinket(MODULE, JigPolicies.SideApplicability.SERVER, Order.LATE,
                Probe.class, () -> new Probe());
    }

    private static void violation(String message) {
        SatchelHealth.violation("[SatchelHealth] VIOLATION: Land builder " + message);
    }

    private static void passed(String key, String message) {
        SatchelHealth.logOnce("landbuilder:" + key, "[SatchelHealth] Land builder probe: " + message);
    }

    /** On the server's level host. Does nothing outside the Overworld. */
    public static final class Probe implements Ticking {

        private enum Step { SPAWN_AREA, ANSWERS, BUILDING, UNLOADING, OVER }

        /** A request of the probe's own, and the states its events have shown. */
        private record Watched(LandRequest request, Set<LandRequest.State> heard) {
            Watched(LandRequest request) {
                this(request, EnumSet.noneOf(LandRequest.State.class));
            }
        }

        private LogicalFoundation foundation;
        private ServerLevel level;
        private SatchelEventBus.Subscription subscription;

        private Step step = Step.SPAWN_AREA;
        private int ticks;
        private List<ChunkPos> spawn;
        private List<ChunkPos> far;
        private Watched there;
        private Watched cancelled;
        private Watched built;
        private boolean asking;

        @Override
        public void onAttach(ScopeInfo info) {
            // The probe is declared for the server only, so this is a cast and not a side check: getChunkNow, the
            // shared spawn and the players are the server level's.
            if (!(info.scope() instanceof LevelScope scope)) return;
            if (!(scope.level() instanceof ServerLevel overworld)) return;
            if (!overworld.dimension().equals(Level.OVERWORLD)) return;

            level = overworld;
            foundation = ScopeInfoImpl.of(info).jigInfo().foundation();
            subscription = foundation.eventBus().subscribe(LandProgress.class, null, SatchelEventBus.Priority.NORMAL,
                    true, MODULE, this::onProgress);

            ChunkPos middle = new ChunkPos(level.getSharedSpawnPos());
            spawn = ChunkPos.rangeClosed(middle, 1).toList();
            ChunkPos corner = new ChunkPos(middle.x + FAR, middle.z);
            far = ChunkPos.rangeClosed(corner, new ChunkPos(corner.x + 1, corner.z + 1)).toList();
        }

        @Override
        public void onDetach(ScopeInfo info) {
            if (subscription != null) subscription.unsubscribe();
        }

        private void onProgress(LandProgress progress) {
            if (asking) violation("posted a LandProgress from inside requestLand");
            Stream.of(there, cancelled, built)
                    .filter(watched -> watched != null && watched.request.id().equals(progress.request().id()))
                    .forEach(watched -> watched.heard.add(progress.request().state()));

            // Said on the tick its last chunk was collected, so that chunk has not had time to unload.
            if (step == Step.BUILDING && built.heard.contains(LandRequest.State.DONE)) {
                if (far.stream().noneMatch(this::isLoaded)) {
                    violation("said DONE for land that is not there, at " + far);
                }
                go(Step.UNLOADING);
            }
        }

        @Override
        public void onTickAfter(ScopeInfo info) {
            if (level == null || step == Step.OVER) return;
            ticks++;

            switch (step) {
                case SPAWN_AREA -> askOnceSpawnIsLoaded();
                case ANSWERS -> checkAnswers();
                case BUILDING -> checkStillBuilding();
                case UNLOADING -> checkUnloaded();
                case OVER -> { }
            }
        }

        private void askOnceSpawnIsLoaded() {
            boolean loaded = spawn.stream().allMatch(this::isLoaded);
            if (!loaded && ticks < SPAWN_WITHIN) return;

            asking = true;
            if (loaded) there = new Watched(Satchel.requestLand(level, spawn));
            else passed("spawn", "the spawn area is not loaded here, so a request for land already there was skipped");
            cancelled = new Watched(Satchel.requestLand(level, far));
            asking = false;

            LandRequest.State state = cancelled.request.cancel();
            if (state != LandRequest.State.CANCELLED) violation("answered " + state + " to cancel()");
            go(Step.ANSWERS);
        }

        private void checkAnswers() {
            boolean answered = cancelled.request.state() == LandRequest.State.CANCELLED && !cancelled.heard.isEmpty()
                    && (there == null || there.heard.contains(LandRequest.State.DONE));
            if (!answered && ticks < ANSWER_WITHIN) return;

            if (there != null) {
                LandRequest request = there.request;
                if (request.state() != LandRequest.State.DONE || request.done() != request.total()) {
                    violation("has the spawn area as " + request.state() + ", " + request.done() + " of "
                            + request.total() + ", though all of it was loaded");
                } else if (!there.heard.equals(EnumSet.of(LandRequest.State.DONE))) {
                    violation("posted " + there.heard + " for land that was all there, expected only DONE");
                } else {
                    passed("spawn", "a request for land already there was done without an order");
                }
            }
            if (!cancelled.heard.equals(EnumSet.of(LandRequest.State.CANCELLED))) {
                violation("posted " + cancelled.heard + " for a request cancelled straight away");
            } else {
                passed("cancel", "a request cancelled straight away ended and said so");
            }
            order();
        }

        private void order() {
            if (LandRules.maxOnOrder() == 0) {
                passed("order", "LandRules:maxOnOrder is 0, so a real order was skipped");
                go(Step.OVER);
            } else if (far.stream().anyMatch(this::isLoaded)) {
                passed("order", "something else has the land at " + far + " loaded, so a real order was skipped");
                go(Step.OVER);
            } else {
                built = new Watched(foundation.landBuilder().requestUnchecked(level, far));
                go(Step.BUILDING);
            }
        }

        private void checkStillBuilding() {
            if (ticks < BUILT_WITHIN) return;

            if (LandRules.maxOnOrder() == 0) {
                passed("order", "LandRules:maxOnOrder was set to 0, so a real order was given up");
            } else {
                violation("has built " + built.request.done() + " of " + far.size() + " chunks in " + ticks
                        + " ticks, and is " + built.request.state());
            }
            built.request.cancel();
            go(Step.OVER);
        }

        private void checkUnloaded() {
            if (far.stream().noneMatch(this::isLoaded)) {
                passed("order", "four chunks were ordered, built and let go at " + far);
                go(Step.OVER);
            } else if (ticks >= UNLOADED_WITHIN) {
                if (level.players().stream().anyMatch(player ->
                        player.chunkPosition().getChessboardDistance(far.get(0)) < PLAYER_NEAR)) {
                    passed("order", "four chunks were ordered and built, and a player nearby keeps them loaded");
                } else {
                    violation("still has the land at " + far + " loaded " + ticks + " ticks after it was built");
                }
                go(Step.OVER);
            }
        }

        private void go(Step next) {
            step = next;
            ticks = 0;
        }

        private boolean isLoaded(ChunkPos pos) {
            return level.getChunkSource().getChunkNow(pos.x, pos.z) != null;
        }
    }
}
