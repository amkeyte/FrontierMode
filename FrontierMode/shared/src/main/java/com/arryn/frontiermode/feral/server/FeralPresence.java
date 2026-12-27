package com.arryn.frontiermode.feral.server;

import com.arryn.frontiermode.core.Adoption;
import com.arryn.frontiermode.core.Presence;
import com.arryn.frontiermode.feral.FeralData;
import com.arryn.frontiermode.feral.FeralTagging;
import com.arryn.frontiermode.feral.HostileJoining;
import com.arryn.frontiermode.feral.common.FeralRules;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.guts.ScopeInfo;
import com.arryn.satchel.common.jig.host.HostJigs;
import com.arryn.satchel.common.jig.level.LevelScope;
import com.arryn.satchel.common.trinket.Ticking;
import com.arryn.satchel.common.util.out.OUT;
import com.arryn.satchel.common.util.schedule.TickDelay;
import com.arryn.satchel.common.util.schedule.TickThrottler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NaturalSpawner;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The Feral mobs in the level now, a Trinket contributed to the level host on the server. It is the
 * shared {@link Presence} helper with Feral's two hooks, plus the level-side tick work that reads it: the
 * re-entry sweep, both despawn rules and the pack diagnostic log, whose bodies are
 * {@link FeralCleanup}'s. Feral keeps no jig, so nothing here is declared on one and nothing is saved.
 *
 * <ul>
 *   <li>A join queues ({@link #join}, from {@link FeralTagging#onHostileJoining}); the tick adopts it, or
 *   drops a cancelled or rejected join.</li>
 *   <li>An adopted mob goes into the pack set (its record says {@code pack}) or the ambient set.</li>
 *   <li>The tick drops a mob when it reports {@code isRemoved()}.</li>
 *   <li>Everything that needs "the Feral mobs here" reads presence and scans nothing.</li>
 * </ul>
 *
 * <p>The throttlers and the despawn timers are fields, so they end with the level's scope. On its first
 * tick it joins the Feral mobs already in the level: a mob in a chunk loaded before this level's scope
 * was ready joined with no presence to take it.
 */
// see wiki frontiermode/architecture/feral/records § Presence: the Feral mobs in the level now
public final class FeralPresence implements Ticking {

    private final Presence present = new Presence();
    private final Set<UUID> packIds = new HashSet<>();

    // Each mob's despawn timer, for the lingering rule that is switched off (FeralCleanup). An entry ends with the mob,
    // in onDrop.
    private final Map<UUID, TickDelay> despawnTimers = new HashMap<>();

    private TickThrottler reentrySweep;
    private TickThrottler diagnostics;
    private TickThrottler liveCount;
    private boolean swept;

    // The minute's tallies of the placement gate's two ambient denials (FeralSpawnGateHandlers), reset by the
    // live count line.
    private int deniedFar;
    private int atCap;

    private final Presence.Hooks hooks = new Presence.Hooks() {
        @Override
        public Adoption adopt(Mob mob, boolean fresh) {
            if (FeralData.isPack(mob)) {
                packIds.add(mob.getUUID());
            }
            return Adoption.ADOPT;
        }

        @Override
        public void onDrop(Mob mob) {
            packIds.remove(mob.getUUID());
            despawnTimers.remove(mob.getUUID());
        }
    };

    /** This level's presence, or empty while Satchel or the level's scope isn't ready. Server thread. */
    public static Optional<FeralPresence> of(Level level) {
        if (!Satchel.isReady()) {
            return Optional.empty();
        }
        return Satchel.trinket(HostJigs.LEVEL_HOST, new LevelScope(level), FeralPresence.class);
    }

    /** A mob that carries the Feral record has joined the level, fresh or loaded from disk. */
    public void join(Mob mob, boolean fresh) {
        present.join(mob, fresh);
    }

    /** The Feral mobs in the level now. A live view; do not change presence while iterating. */
    Collection<Mob> mobs() {
        return present.mobs();
    }

    int count() {
        return present.count();
    }

    /**
     * How many ambient Feral (not pack members) are within {@code radius} blocks of {@code player} now. What the
     * placement gate caps. Server thread.
     */
    // see wiki frontiermode/architecture/feral/spawning § Ambient Feral are capped
    public int ambientNear(Player player, double radius) {
        double radiusSqr = radius * radius;
        int n = 0;
        for (Mob mob : present.mobs()) {
            if (!packIds.contains(mob.getUUID()) && mob.distanceToSqr(player) <= radiusSqr) {
                n++;
            }
        }
        return n;
    }

    /** The placement gate denied a natural spawn for being beyond the ambient radius of the nearest player. */
    public void tallyDeniedFar() {
        deniedFar++;
    }

    /** The placement gate denied a natural spawn because the nearest player is at the ambient cap. */
    public void tallyAtCap() {
        atCap++;
    }

    int packCount() {
        return packIds.size();
    }

    boolean isPack(UUID uuid) {
        return packIds.contains(uuid);
    }

    Map<UUID, TickDelay> despawnTimers() {
        return despawnTimers;
    }

    TickThrottler diagnosticsThrottler(Level level) {
        if (diagnostics == null) {
            diagnostics = new TickThrottler(20, level::getGameTime);
        }
        return diagnostics;
    }

    @Override
    public void onAttach(ScopeInfo info) {
        OUT.debug("[Feral] FeralPresence attached to " + info.debugName());
    }

    @Override
    public void onTickAfter(ScopeInfo info) {
        if (!(info.level() instanceof ServerLevel level)) {
            return;
        }
        if (!swept) {
            swept = true;
            joinFeralAlreadyInLevel(level);
        }
        present.tick(level, hooks);

        FeralCleanup.logPackDiagnostics(level, this);
        logLiveCount(level);

        if (reentrySweep == null) {
            reentrySweep = new TickThrottler(FeralRules.reentrySweepIntervalTicks(), level::getGameTime);
        }
        if (reentrySweep.allow()) {
            FeralCleanup.sweep(level, this);
        }
    }

    /**
     * Once a minute per level: the ambient and pack counts in presence, the level's hostile count against
     * vanilla's cap, and the minute's two denial tallies, which then reset. The hostile part is skipped while
     * vanilla has not yet run a spawn pass.
     */
    // see wiki frontiermode/architecture/feral/spawning § Ambient Feral are capped
    private void logLiveCount(ServerLevel level) {
        if (liveCount == null) {
            liveCount = new TickThrottler(1200, level::getGameTime);
        }
        if (!liveCount.allow()) {
            return;
        }
        String hostiles = "";
        NaturalSpawner.SpawnState state = level.getChunkSource().getLastSpawnState();
        if (state != null) {
            int cap = MobCategory.MONSTER.getMaxInstancesPerChunk() * state.getSpawnableChunkCount() / 289;
            hostiles = ", hostiles " + state.getMobCategoryCounts().getInt(MobCategory.MONSTER) + "/" + cap;
        }
        OUT.debug("[Feral] live: ambient " + (present.count() - packIds.size()) + ", pack " + packIds.size()
                + hostiles + ", denied far " + deniedFar + ", at cap " + atCap);
        deniedFar = 0;
        atCap = 0;
    }

    /**
     * The one catch-up scan, run on the first tick and never repeated: a Feral mob in a chunk that loaded
     * before this level's scope was ready joined with no presence to take it, so this finds the ones that
     * carry the record and queues them as loaded from disk. Every later join reaches presence through
     * {@link HostileJoining}.
     */
    // see wiki frontiermode/architecture/feral/records § Presence: the Feral mobs in the level now
    private void joinFeralAlreadyInLevel(ServerLevel level) {
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof Mob mob && FeralData.has(mob)) {
                present.join(mob, false);
            }
        }
    }

    @Override
    public String describe() {
        return "Feral presence: " + present.count() + " present (" + packIds.size() + " in the pack)";
    }
}
