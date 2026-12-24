package com.arryn.frontiermode.boss;

import com.arryn.frontiermode.FrontierKeys;
import com.arryn.frontiermode.boss.common.BossKind;
import com.arryn.frontiermode.boss.common.BossKinds;
import com.arryn.frontiermode.boss.common.Spawned;
import com.arryn.frontiermode.boss.common.bundle.BossBundle;
import com.arryn.frontiermode.boss.common.fixture.BossFixture;
import com.arryn.frontiermode.boss.common.fixture.BossRecord;
import com.arryn.frontiermode.boss.common.fixture.MaterializeOutcome;
import com.arryn.frontiermode.boss.server.LoadedBodies;
import com.arryn.frontiermode.core.Adoption;
import com.arryn.frontiermode.core.Dismissal;
import com.arryn.frontiermode.core.Presence;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.fixture.SatchelFixture;
import com.arryn.satchel.common.jig.guts.ScopeInfo;
import com.arryn.satchel.common.jig.level.LevelScope;
import com.arryn.satchel.common.trinket.Ticking;
import com.arryn.satchel.common.util.Ids;
import com.arryn.satchel.common.util.out.OUT;
import com.arryn.satchel.common.util.schedule.SchedulerClock;
import com.arryn.satchel.common.util.schedule.TickDelay;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The level-scope Trinket on {@code BOSS_JIG} that holds a level's {@link Boss}es, on each side (wiki/
 * frontiermode/architecture/boss.md § The Boss object and the roster). One per level, built by Satchel when
 * the scope loads; it keeps no state of its own that is not derived from the fixture and the mobs, apart from
 * the delayed flush.
 *
 * <p><b>It derives from state every tick,</b> on both sides: it builds a {@code Boss} for a whole entry, drops
 * one for a removed record, and pushes or ends interest on its side's {@code BOSS_MOB_JIG} as a record's
 * {@code bossEntityId} is set or cleared. On the server the changes come from the validated mutations; on the
 * client they arrive in a parcel. It waits on {@link #isReady} until the first parcel has arrived.
 *
 * <p><b>It builds a {@code Boss} only from a whole entry:</b> the base record and the kind's own record (the
 * kind answers {@code isComplete}). The two live in different bundles, so on a client they arrive as separate
 * parcels, in either order; a half entry waits, and the server follows the same rule so that both sides run
 * one code path. An entry still half after {@link #ENTRY_TIMEOUT_TICKS} is a programming error and throws.
 *
 * <p>It hands each {@code Boss} it builds to the {@link RecordAbilities} Trinket before any lifecycle step, and
 * takes it back when it drops the {@code Boss}. On the server it also has each {@code Boss} keep its body loaded and
 * take its step of the base lifecycle, removes a body that no record names (boss/held-bodies.md § An extra body), and
 * owns the delayed durability flush (boss.md § Cascade durability).
 */
public final class BossRoster implements Ticking {

    /**
     * Ticks a half entry may wait before it is a programming error. A constant of the roster, not a
     * {@code Tunable}: {@code Tunable}s are server-only and the client needs the same number.
     */
    static final int ENTRY_TIMEOUT_TICKS = 600;

    private static final long FLUSH_DELAY_TICKS = 20;

    // By bossId, in the order the roster built them.
    private final Map<UUID, Boss> bosses = new LinkedHashMap<>();

    // The entity-to-Boss map: the entity ids this roster holds interest in.
    private final Map<UUID, Boss> byEntity = new HashMap<>();

    // bossId -> the entity id this roster holds interest in on its side's BOSS_MOB_JIG.
    private final Map<UUID, UUID> held = new HashMap<>();

    // bossId -> an entity id whose interest has ended on a terminal leave while the record still names it
    // (a defeated record's dead body), so it is not pushed again.
    private final Map<UUID, UUID> ended = new HashMap<>();

    // bossId -> ticks a half entry has waited.
    private final Map<UUID, Integer> waiting = new HashMap<>();

    // Server only: the mobs that joined the level carrying a boss's id, until the next tick has looked at whose they are.
    // Presence is here for its queue and its check that the join went through, so nothing is ever adopted.
    private final Presence joinedBodies = new Presence();

    private final Presence.Hooks joinedHooks = new Presence.Hooks() {
        @Override
        public Adoption adopt(Mob mob, boolean fresh) {
            dismissIfExtra(mob);
            return Adoption.LEAVE_OUT;
        }

        @Override
        public void onDrop(Mob mob) {
        }
    };

    // Server only: the bodies that were given up on because they were not in the level. One may only be out of it while the
    // land it stands in loads, and the game posts no join when it is back, so the roster looks for them itself.
    private final Set<UUID> givenUpOn = new HashSet<>();

    // Whether the one-time look at the bodies that joined before this roster stood has run.
    private boolean lookedAtLoaded;

    // The server's delayed durability flush; null means nothing pending.
    private TickDelay pendingFlush;

    // The level's base fixture, as of the last tick; what the record lookups read.
    private BossFixture fixture;

    // The record-abilities Trinket, declared after this one; found on the first tick, when it is attached.
    private RecordAbilities recordAbilities;

    // Probe: whether this roster's first tick has been logged.
    private boolean firstTickLogged;

    /** Ready once the base fixture is: on a client, once the first parcel has arrived. */
    @Override
    public boolean isReady(ScopeInfo info) {
        return info.ask(FrontierKeys.BOSS_BUNDLE)
                .flatMap(BossBundle::boss)
                .map(SatchelFixture::isReady)
                .orElse(false);
    }

    /**
     * Creates the Boss bundle at attach, the pattern {@code ScopeInfo.getOrCreate} documents for a Trinket that needs
     * its bundle then. The call is for the server: {@link #isReady} only asks for the bundle, and nothing else is shown
     * to create it there before the roster's first tick on a fresh world. A client needs no call, since the client
     * engine creates a bundle when its parcel arrives; there, as wherever the bundle exists, the call only finds it.
     */
    @Override
    public void onAttach(ScopeInfo info) {
        info.getOrCreate(FrontierKeys.BOSS_BUNDLE);
    }

    @Override
    public void onTickAfter(ScopeInfo info) {
        LevelScope scope = info.scopeAs();
        Level level = scope.level();

        BossBundle bundle = info.getOrCreate(FrontierKeys.BOSS_BUNDLE);
        fixture = bundle.getOrCreateFixture(FrontierKeys.BOSS, BossFixture::new);

        if (!firstTickLogged) {
            firstTickLogged = true;
            OUT.debug("[Boss] BossRoster first tick on the " + side() + " side: " + fixture.all().size()
                    + " record(s) in the fixture.");
        }

        if (recordAbilities == null) {
            // Empty means the scope is not standing yet: standby, and no Boss is built without its abilities.
            recordAbilities = Satchel.trinket(FrontierKeys.BOSS_JIG, scope, RecordAbilities.class).orElse(null);
            if (recordAbilities == null) {
                return;
            }
        }

        reconcile(level, fixture);

        if (Satchel.isServer()) {
            pollFlush(bundle);
            if (!lookedAtLoaded) {
                lookedAtLoaded = true;
                LoadedBodies.in(level).forEach(this::bodyJoined);
            }
            queueReturned(level);
            joinedBodies.tick(level, joinedHooks);
            for (Boss boss : List.copyOf(bosses.values())) {
                boss.keepBody(level, fixture);
                boss.advance(level, fixture);
            }
        }
    }

    /** Queues a mob that has joined the level carrying a boss's id; see {@link BossBodyJoining}. */
    void bodyJoined(Mob mob) {
        joinedBodies.join(mob, false);
    }

    /**
     * Gives up on the body {@code record} names, which is not in the level: the record goes back to unmaterialized, and
     * the body is removed if it turns up after all.
     */
    void giveUpOnBody(BossFixture fixture, BossRecord record) {
        givenUpOn.add(record.bossEntityId());
        fixture.CRUD.dematerialize(record.bossId());
        scheduleFlush();
    }

    /** Queues each body that was given up on and is in the level now, as {@link #bodyJoined} does one that joins. */
    private void queueReturned(Level level) {
        givenUpOn.removeIf(entityId -> {
            Optional<Entity> returned = Satchel.require().egress().getEntity(level, entityId);
            if (returned.isPresent() && returned.get() instanceof Mob mob && BossBodyJoining.passes(mob)) {
                bodyJoined(mob);
            }
            return returned.isPresent();
        });
    }

    /**
     * Removes {@code mob}, which carries a boss's id, if that boss's record in this level does not name it. A server crash
     * can leave one, since a record and a body are saved apart, and so can a removal or a forced spawn while it was
     * unloaded.
     */
    private void dismissIfExtra(Mob mob) {
        UUID bossId = BossData.bossId(mob).orElseThrow();
        Optional<BossRecord> record = fixture.get(bossId);
        if (!BossRecord.isExtra(record, mob.getUUID())) {
            return;
        }
        String names = record.isEmpty() ? "there is no record of that boss"
                : record.get().materialized() ? "its record names entity " + Ids.shortId(record.get().bossEntityId())
                : "its record names no body";
        OUT.warn("[Boss] dismissIfExtra(): entity " + Ids.shortId(mob.getUUID()) + " at " + mob.blockPosition()
                + " was a body of bossId=" + Ids.shortId(bossId) + ", and " + names + " -- removing it.");
        Dismissal.dismiss(mob);
    }

    /**
     * The scope is unloading: end every interest this roster pushed, since Satchel does not clear it, and let every held
     * body go.
     */
    @Override
    public void onDetach(ScopeInfo info) {
        if (!held.isEmpty()) {
            for (UUID entityId : List.copyOf(held.values())) {
                Satchel.mobJig(FrontierKeys.BOSS_MOB_JIG).lostInterest(entityId);
            }
        }
        bosses.values().forEach(Boss::letBodyGo);
        fixture = null;
        recordAbilities = null;
        held.clear();
        ended.clear();
        byEntity.clear();
        bosses.clear();
        waiting.clear();
        givenUpOn.clear();
        pendingFlush = null;
    }

    @Override
    public String describe() {
        return bosses.size() + " boss(es), " + held.size() + " held interest(s)";
    }

    // The side this roster is on, for the probe lines.
    private static String side() {
        return Satchel.isServer() ? "server" : "client";
    }

    // ------------------------------------------------------------------
    // Queries
    // ------------------------------------------------------------------

    /** The {@code Boss} for a boss id, if its entry is whole. */
    public Optional<Boss> boss(UUID bossId) {
        return Optional.ofNullable(bosses.get(bossId));
    }

    /** The {@code Boss} whose live body has this entity id: "find the boss for this entity". */
    public Optional<Boss> bossFor(UUID entityId) {
        return Optional.ofNullable(byEntity.get(entityId));
    }

    /** A snapshot of every {@code Boss} this level holds. */
    public List<Boss> bosses() {
        return List.copyOf(bosses.values());
    }

    /** How many bosses of {@code kindKey} this level holds. */
    public long count(String kindKey) {
        return bosses.values().stream().filter(boss -> boss.kind().equals(kindKey)).count();
    }

    /**
     * Whether the entity with this id is a live boss: one this roster holds whose record is alive. The lookup
     * {@code BossMarkers} answers from, on the server and, through its cache, on the client.
     */
    public boolean isLive(UUID entityId) {
        return recordOf(entityId).map(BossRecord::alive).orElse(false);
    }

    /** The kind key of the live boss with this entity id, from its record, or empty for anything else. */
    public Optional<String> kindOf(UUID entityId) {
        return recordOf(entityId).filter(BossRecord::alive).map(BossRecord::kind);
    }

    /** The size multiplier of the boss with this entity id, from its record, or {@code 1.0F} for anything else. */
    public float scaleOf(UUID entityId) {
        return recordOf(entityId).map(BossRecord::scale).orElse(1.0F);
    }

    private Optional<BossRecord> recordOf(UUID entityId) {
        Boss boss = byEntity.get(entityId);
        if (boss == null || fixture == null) {
            return Optional.empty();
        }
        return fixture.get(boss.bossId());
    }

    // ------------------------------------------------------------------
    // Reconciliation, on both sides
    // ------------------------------------------------------------------

    private void reconcile(Level level, BossFixture fixture) {
        Set<UUID> recorded = new HashSet<>();
        for (BossRecord record : fixture.all()) {
            UUID bossId = record.bossId();
            recorded.add(bossId);

            Boss boss = bosses.get(bossId);
            if (boss == null) {
                BossKind kind = BossKinds.get(record.kind()).orElseThrow(() -> new IllegalStateException(
                        "[Boss] reconcile(): bossId=" + bossId + " names kind \"" + record.kind()
                                + "\", which is not registered."));
                if (!kind.isComplete(level, bossId)) {
                    int waited = waiting.merge(bossId, 1, Integer::sum);
                    if (waited > ENTRY_TIMEOUT_TICKS) {
                        throw new IllegalStateException("[Boss] reconcile(): the entry for bossId=" + bossId
                                + " is still half after " + ENTRY_TIMEOUT_TICKS + " ticks: kind \"" + record.kind()
                                + "\" has no record of its own for it.");
                    }
                    continue;
                }
                waiting.remove(bossId);
                boss = new Boss(bossId, record.kind(), this);
                bosses.put(bossId, boss);
                OUT.debug("[Boss] BossRoster built boss " + Ids.shortId(bossId) + " (kind " + record.kind()
                        + ") on the " + side() + " side.");
                // Before syncInterest and any advance: a body that materializes on this tick already has its
                // Persistent, and a loss in the meantime is not read as a transient boss's.
                recordAbilities.bossBuilt(level, boss);
            }
            syncInterest(boss, record);
        }

        for (Iterator<Map.Entry<UUID, Boss>> it = bosses.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Boss> entry = it.next();
            UUID bossId = entry.getKey();
            if (recorded.contains(bossId)) {
                continue;
            }
            entry.getValue().letBodyGo();
            UUID entityId = held.get(bossId);
            if (entityId != null) {
                stopHolding(bossId, entityId);
            }
            ended.remove(bossId);
            recordAbilities.bossDropped(bossId);
            it.remove();
        }
        waiting.keySet().retainAll(recorded);
        // A transient boss is dropped at its death, ahead of the leave that follows it by about 20 ticks, and that
        // leave ends interest for a boss this roster no longer holds.
        ended.keySet().retainAll(recorded);
    }

    /**
     * Pushes interest when the record names an entity (alive or not, so a defeated record whose body is
     * unloaded keeps its interest), and ends it when the record stops naming it.
     */
    private void syncInterest(Boss boss, BossRecord record) {
        UUID bossId = boss.bossId();
        UUID wanted = record.bossEntityId();
        UUID current = held.get(bossId);

        if (wanted == null || !wanted.equals(ended.get(bossId))) {
            ended.remove(bossId);
        }
        if (wanted != null && wanted.equals(current)) {
            return;
        }
        if (current != null) {
            stopHolding(bossId, current);
        }
        if (wanted != null && !wanted.equals(ended.get(bossId))) {
            startHolding(boss, wanted);
        }
    }

    /** The entity-to-{@code Boss} map is updated before the interest call, as the spawn order requires. */
    private void startHolding(Boss boss, UUID entityId) {
        mapBody(boss, entityId);
        Satchel.mobJig(FrontierKeys.BOSS_MOB_JIG).interest(entityId);
    }

    private void mapBody(Boss boss, UUID entityId) {
        byEntity.put(entityId, boss);
        held.put(boss.bossId(), entityId);
        OUT.debug("[Boss] BossRoster holds entity " + Ids.shortId(entityId) + " for boss "
                + Ids.shortId(boss.bossId()) + " on the " + side() + " side.");
    }

    private void stopHolding(UUID bossId, UUID entityId) {
        held.remove(bossId);
        byEntity.remove(entityId);
        Satchel.mobJig(FrontierKeys.BOSS_MOB_JIG).lostInterest(entityId);
    }

    /**
     * A terminal {@code Leaving}, or a defeated body dismissed on load, ends the interest in {@code entityId}.
     * The record may still name it, so it is remembered and not pushed again.
     */
    void endInterest(UUID bossId, UUID entityId) {
        if (entityId.equals(held.get(bossId))) {
            stopHolding(bossId, entityId);
        }
        ended.put(bossId, entityId);
    }

    // ------------------------------------------------------------------
    // Materialization, on the server
    // ------------------------------------------------------------------

    /**
     * The mob a kind spawned is in the level: the order is fixed (boss.md § Spawn). The record's materialize
     * sets the entity id, the chunk and the scale, and the body is given its boss's id and, for a {@code Persistent}
     * boss, made persistent. Then the entity-to-{@code Boss} map is updated, then a {@code Persistent} boss's body is
     * held, in the same call as the spawn, since the kind may have let its site's land go. Then {@code interest}
     * returns the mob scope and its Trinkets attach.
     */
    void materialized(Boss boss, BossFixture fixture, Spawned spawned) {
        Mob mob = spawned.mob();
        UUID bossId = boss.bossId();

        fixture.CRUD.materialize(bossId, mob.getUUID(), mob.chunkPosition(), spawned.scale());
        boss.onMaterialized(mob);

        UUID old = held.get(bossId);
        if (old != null) {
            stopHolding(bossId, old);
        }
        ended.remove(bossId);
        mapBody(boss, mob.getUUID());
        // The hold on the last body's chunk ends here, and with it what was known of that body's clock.
        boss.letBodyGo();
        boss.keepBody(mob.level(), fixture);
        Satchel.mobJig(FrontierKeys.BOSS_MOB_JIG).interest(mob.getUUID());
    }

    /**
     * Has {@code bossId}'s body spawned with nobody near ({@code /boss mob spawn}, boss/lifecycle.md § A forced
     * spawn): the same {@code Boss} path as the tick, except it does not wait for somebody to load the position's
     * chunk, works on a record that has no entity or a stale one, and clears the respawn state, which is the way
     * back from a repeat-death suspension. It loads and builds no land, so a site that is not ready answers
     * {@code NOT_READY} and the tick goes on asking until the body is there. An entry that is not whole answers
     * {@code NO_RECORD}. A defeated record answers {@code DEFEATED} before anything is changed: a defeated
     * boss is done, and a body spawned for it would be one the record never adopts.
     */
    MaterializeOutcome forceMaterialize(Level level, BossFixture fixture, UUID bossId) {
        Boss boss = bosses.get(bossId);
        Optional<BossRecord> recordOpt = fixture.get(bossId);
        if (recordOpt.isEmpty() || boss == null) {
            OUT.warn("[Boss] forceMaterialize(): no record, or an entry that is not whole, for bossId="
                    + Ids.shortId(bossId));
            return MaterializeOutcome.NO_RECORD;
        }
        BossRecord record = recordOpt.get();

        // The same flag Boss.advance checks. Before anything is changed: no teleport, no stale-id clear,
        // no site, no spawn.
        if (!record.alive()) {
            OUT.warn("[Boss] forceMaterialize(): bossId=" + Ids.shortId(bossId)
                    + " is defeated -- refusing: a defeated boss is done.");
            return MaterializeOutcome.DEFEATED;
        }

        if (!record.positioned()) {
            OUT.warn("[Boss] forceMaterialize(): bossId=" + Ids.shortId(bossId)
                    + " has no finalized position yet (still looking for a spot)"
                    + " -- cannot force-materialize.");
            return MaterializeOutcome.NOT_POSITIONED;
        }

        BlockPos position = record.position();
        boolean replacing = false;
        if (record.materialized()) {
            // The record says it has an entity. If that entity is alive out in the world, an admin who
            // asked for a spawn wants it home: teleport it, as the leash would. Where home is not loaded, the next tick
            // loads that chunk for it.
            Optional<Entity> existing = Satchel.require().egress().getEntity(level, record.bossEntityId());
            if (existing.isPresent() && existing.get() instanceof Mob live && live.isAlive()) {
                boss.sendHome(fixture, live, position);
                OUT.info("[Boss] forceMaterialize(): bossId=" + Ids.shortId(bossId) + " was alive at "
                        + live.blockPosition() + " -- teleported it back to " + position);
                return MaterializeOutcome.TELEPORTED_HOME;
            }
            // No live entity: it is missing, or its chunk is still loading after a start. An admin override
            // replaces it, and the old one is removed if it turns up.
            OUT.warn("[Boss] forceMaterialize(): bossId=" + Ids.shortId(bossId) + " is recorded as"
                    + " materialized (entity " + Ids.shortId(record.bossEntityId()) + ") but none is present"
                    + " -- clearing the stale entity and spawning a fresh one. If the old one turns up, it is"
                    + " removed.");
            giveUpOnBody(fixture, record);
            replacing = true;
        }

        // An admin spawn is the way back from a repeat-death suspension.
        boss.clearRespawnState();
        boss.askForBody();
        MaterializeOutcome outcome = boss.trySpawn(level, fixture, position);
        switch (outcome) {
            case NOT_READY -> OUT.info("[Boss] forceMaterialize(): the site of bossId=" + Ids.shortId(bossId) + " at "
                    + position + " is not ready yet (kind " + boss.kind() + ") -- it spawns by itself once it is.");
            case DECLINED -> OUT.warn("[Boss] forceMaterialize(): kind " + boss.kind() + " declined to spawn bossId="
                    + Ids.shortId(bossId) + " at " + position + ".");
            default -> OUT.info("[Boss] forceMaterialize(): spawned bossId=" + Ids.shortId(bossId) + " at " + position);
        }
        return replacing && outcome == MaterializeOutcome.SPAWNED ? MaterializeOutcome.SPAWNED_REPLACING : outcome;
    }

    // ------------------------------------------------------------------
    // The delayed durability flush (boss.md § Cascade durability), on the server
    // ------------------------------------------------------------------

    /**
     * Schedules a single delayed {@code forceWriteToDisk()} call, or coalesces into one already pending on
     * this level. Called after every {@code markDefeated} that returns {@code true} and after every
     * {@code dematerialize} -- regardless of whether the kind's {@code onDefeat} then does anything, since
     * the mark itself is a real mutation worth protecting. By the time the delay elapses, every bundle the
     * cascade mutated has had its own automatic {@code EXECUTION_PULSE} refresh run, so the one forced write
     * catches every sibling through the level-wide {@code save()}.
     */
    void scheduleFlush() {
        if (pendingFlush == null) {
            pendingFlush = new TickDelay(FLUSH_DELAY_TICKS, new SchedulerClock.AutoClock());
        } else {
            // An earlier, still-pending flush on this level -- coalesce two near-simultaneous defeats into
            // one eventual write instead of two.
            pendingFlush.reset();
        }
    }

    /**
     * Fires the pending delayed flush once its delay elapses, then clears it back to {@code null} rather
     * than leaving it in its fired state, so a later defeat starts a genuinely fresh delay.
     */
    private void pollFlush(BossBundle bundle) {
        if (pendingFlush != null && pendingFlush.allow()) {
            bundle.forceWriteToDisk();
            pendingFlush = null;
        }
    }
}
