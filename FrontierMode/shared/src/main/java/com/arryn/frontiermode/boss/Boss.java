package com.arryn.frontiermode.boss;

import com.arryn.frontiermode.boss.common.BossDeath;
import com.arryn.frontiermode.boss.common.BossKind;
import com.arryn.frontiermode.boss.common.BossKinds;
import com.arryn.frontiermode.boss.common.DeathVerdict;
import com.arryn.frontiermode.boss.common.DefeatCause;
import com.arryn.frontiermode.boss.common.DefeatOutcome;
import com.arryn.frontiermode.boss.common.HeldMob;
import com.arryn.frontiermode.boss.common.LossOutcome;
import com.arryn.frontiermode.boss.common.MobLook;
import com.arryn.frontiermode.boss.common.RespawnPoll;
import com.arryn.frontiermode.boss.common.SiteOutcome;
import com.arryn.frontiermode.boss.common.Spawned;
import com.arryn.frontiermode.boss.common.fixture.BossFixture;
import com.arryn.frontiermode.boss.common.fixture.BossRecord;
import com.arryn.frontiermode.boss.common.fixture.MaterializeOutcome;
import com.arryn.frontiermode.core.Dismissal;
import com.arryn.frontiermode.core.RecordChange;
import com.arryn.frontiermode.core.server.ServerLandHold;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.guts.LeaveReason;
import com.arryn.satchel.common.jig.guts.ScopeInfo;
import com.arryn.satchel.common.jig.mob.MobScope;
import com.arryn.satchel.common.trinket.Leaving;
import com.arryn.satchel.common.util.Ids;
import com.arryn.satchel.common.util.out.OUT;
import com.arryn.satchel.common.util.schedule.SchedulerClock;
import com.arryn.satchel.common.util.schedule.TickDelay;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/**
 * A boss's runtime view: built by the {@link BossRoster} from a whole entry, never saved. It holds the boss's identity
 * and kind, the mob (empty until the mob loads), and the transient state the lifecycle needs: the damage tally, the
 * respawn delay, the repeat-death count, the suspended flag, the asked-for mark, the retiring flag and the hold on its
 * body's chunk. It reads the base record from the fixture and keeps no copy.
 *
 * <p>On the server it keeps the body of a boss that has {@link Persistent} loaded, and runs the base lifecycle
 * (position, site, spawn) and the endings: a death is settled at the death, and the endings that are not deaths reach
 * it through {@link Leaving}. A loss goes to the {@link Persistent} ability when the kind subscribed one: the record
 * returns to unmaterialized and the boss respawns at home. Without one the boss is transient, and a defeat or a loss
 * drops its record.
 */
// see wiki frontiermode/architecture/boss/model § The Boss object and the roster,
//     wiki frontiermode/architecture/boss/held-bodies
public final class Boss implements Leaving {

    private final UUID bossId;
    private final String kindKey;
    private final BossRoster roster;

    // Set when the mob's scope attaches this Boss to the mob-abilities host, cleared when it detaches.
    private Mob mob;

    // The working copy of the pooled damage tally (boss.md § What counts as a defeat): health players' own hits
    // have removed from this boss's body, less what has healed back. The durable copy is saved with the body
    // (BossData), written whenever this changes and read back when the body attaches; a new body starts it at
    // zero, and it reads as zero while the body is unloaded.
    private double playerDamage;

    // The Info text for the armor a hit by an asker would take now (boss.md § The ArmorAnswer ability), as the kind's
    // ArmorAnswer reads it; "armor none" for a boss without one.
    private Function<Optional<Player>, String> armorDescriber = asker -> "armor none";

    // Whether the death event for the current body has been settled, so a Leaving(KILLED) that follows it
    // does nothing.
    private boolean deathHandled;

    // Set only while a given defeat's own kill runs: who gave it, and what the kind answered at the death.
    private Player giver;
    private DefeatOutcome givenOutcome;

    // Set by the project's own removals before they discard the body, so the generic rule never reads them
    // as a loss.
    private boolean retiring;

    // The Persistent ability the kind subscribed to the record host, set at its attach and cleared at its
    // detach; null means the boss is transient.
    private Persistent persistent;

    // The respawn state of the Persistent loss path (boss.md § Player credit and non-player death).
    private int nonPlayerDeaths;
    private TickDelay respawnDelay;
    private boolean respawnSuspended;

    // Set by a forced spawn until its body is spawned or declined (boss/lifecycle.md § A forced spawn): the lifecycle does
    // not wait for somebody to load the position's chunk.
    private boolean askedFor;

    // Keeps the body of a boss that has Persistent loaded; null until there is one to keep. Server only.
    private HeldMob heldBody;

    Boss(UUID bossId, String kindKey, BossRoster roster) {
        this.bossId = bossId;
        this.kindKey = kindKey;
        this.roster = roster;
    }

    public UUID bossId() {
        return bossId;
    }

    /** The key of the {@link BossKind} that owns this boss. */
    public String kind() {
        return kindKey;
    }

    /** The boss's live mob, empty until its scope attaches. */
    public Optional<Mob> mob() {
        return Optional.ofNullable(mob);
    }

    /**
     * What this {@code Boss} knows that its record does not, for the Info report: the player-damage tally, the respawn
     * state, whether the kind subscribed {@code Persistent}, and the armor a hit by {@code asker} would take now.
     */
    public String describe(Optional<Player> asker) {
        String respawn;
        if (respawnSuspended) {
            respawn = "suspended (" + nonPlayerDeaths + " non-player deaths)";
        } else if (respawnDelay != null) {
            respawn = "pending (" + nonPlayerDeaths + " non-player deaths)";
        } else {
            respawn = "ready";
        }
        return String.format("player damage %.1f, respawn %s, %s, %s", playerDamage, respawn,
                persistent != null ? "persistent" : "transient", describeArmor(asker));
    }

    // "armor 0.62 x1.38", with "(inert)" after it on Peaceful or while armor adjustment is off, or "armor none"; a body
    // that is not loaded has no one to read for.
    private String describeArmor(Optional<Player> asker) {
        return mob == null ? "armor none" : armorDescriber.apply(asker);
    }

    /** Adds health a player's own hit actually removed (after armor, capped at what the boss had left). */
    public void addPlayerDamage(float healthRemoved) {
        playerDamage += healthRemoved;
        saveTally();
    }

    /** Takes back health the body recovered, so damage it has since healed does not count. Never below zero. */
    public void removePlayerDamage(double healthRecovered) {
        playerDamage = Math.max(0.0, playerDamage - healthRecovered);
        saveTally();
    }

    /**
     * Total health players' own damage has removed from this boss's current body so far, less what has healed
     * back. Zero while the body is unloaded, until it attaches.
     */
    public double playerDamage() {
        return playerDamage;
    }

    // Mirrors the working copy to the body, which saves it. No body attached means nothing to mirror to.
    private void saveTally() {
        mob().ifPresent(body -> BossData.writePlayerDamage(body, playerDamage));
    }

    // ArmorAnswer hands over its read for an asker, so the Info line can say what a hit by them would take now.
    void setArmorDescriber(Function<Optional<Player>, String> describer) {
        armorDescriber = Objects.requireNonNull(describer, "describer");
    }

    /** Marks the boss as being removed by the project, ahead of discarding its body. */
    public void retire() {
        retiring = true;
    }

    public boolean retiring() {
        return retiring;
    }

    // ------------------------------------------------------------------
    // Respawn state -- transient, so a restart just makes a delayed or suspended boss materialize as soon as
    // its home chunk loads.
    // ------------------------------------------------------------------

    /**
     * Polls whether the boss may materialize this tick: {@link RespawnPoll#WAITING} while auto-respawn is suspended
     * by the repeat-death cap or while its respawn delay is still running, {@link RespawnPoll#READY} when the delay has
     * just run out (the poll consumes it), and {@link RespawnPoll#NOT_PENDING} for a boss with no pending state, which
     * is always ready. Counted once per tick per unmaterialized record, so the delay runs down in real ticks even
     * while the home chunk is unloaded.
     */
    public RespawnPoll respawnReady() {
        if (respawnSuspended) {
            return RespawnPoll.WAITING;
        }
        if (respawnDelay == null) {
            return RespawnPoll.NOT_PENDING;
        }
        if (respawnDelay.allow()) {
            respawnDelay = null;
            return RespawnPoll.READY;
        }
        return RespawnPoll.WAITING;
    }

    /**
     * Forgets the consecutive-death count, pending delay, suspension and a forced spawn still waiting for its site: on
     * a defeat, a record removal and an admin {@code /boss mob spawn}.
     */
    public void clearRespawnState() {
        nonPlayerDeaths = 0;
        respawnDelay = null;
        respawnSuspended = false;
        askedFor = false;
    }

    /** Marks the boss as asked for, so that its body comes with nobody near. A restart forgets it. */
    void askForBody() {
        askedFor = true;
    }

    /**
     * Counts a loss against the repeat-death cap; under the cap, arms the respawn delay, at the cap suspends
     * auto-respawn (the record stays alive and unmaterialized until {@code /boss mob spawn}). The two settings
     * are {@code Persistent}'s, which calls this.
     *
     * @return {@link LossOutcome#RESPAWN_PENDING} under the cap; {@link LossOutcome#RESPAWN_SUSPENDED} if the cap was
     *         reached
     */
    LossOutcome countLoss(BossFixture fixture, int delayTicks, int cap) {
        nonPlayerDeaths++;
        if (nonPlayerDeaths >= cap) {
            respawnSuspended = true;
            respawnDelay = null;
            BlockPos position = fixture.get(bossId).map(BossRecord::position).orElse(null);
            OUT.warn("[Boss] countLoss(): bossId=" + Ids.shortId(bossId) + " (position " + position
                    + ") has died to non-player causes " + nonPlayerDeaths + " times in a row -- auto-respawn"
                    + " suspended. Use /boss mob spawn to bring it back (that resets the count).");
            return LossOutcome.RESPAWN_SUSPENDED;
        }
        respawnDelay = new TickDelay(Math.max(1, delayTicks), new SchedulerClock.AutoClock());
        return LossOutcome.RESPAWN_PENDING;
    }

    /** Called by the {@code Persistent} ability as it attaches. */
    void attachPersistent(Persistent ability) {
        persistent = ability;
    }

    /** Called by the {@code Persistent} ability as it detaches; only its own attach is cleared. */
    void detachPersistent(Persistent ability) {
        if (persistent == ability) {
            persistent = null;
        }
    }

    /** Schedules the roster's delayed, coalesced durability flush. */
    // see wiki frontiermode/architecture/boss/lifecycle § Cascade durability
    void scheduleFlush() {
        roster.scheduleFlush();
    }

    // ------------------------------------------------------------------
    // The held body -- on the server, one Boss at a time, from the roster's tick
    // ------------------------------------------------------------------

    /**
     * Whether the game is not ticking the body, which nobody is near: it stands where it was, and its abilities tick
     * on. An ability that would do the wrong thing then asks this first. Never for a transient boss, whose body is not
     * kept loaded.
     */
    // see wiki frontiermode/architecture/boss/held-bodies § Stasis
    public boolean inStasis() {
        return persistent != null && heldBody != null && heldBody.inStasis();
    }

    /**
     * Keeps the body of a boss that has {@code Persistent} loaded, whether or not anybody is near, and has a missing
     * one replaced. A boss with no body to keep, one just defeated or lost included, has its chunk let go. Before
     * {@link #advance}, so a new body for a missing one can come in the same tick.
     */
    // see wiki frontiermode/architecture/boss/held-bodies § Each tick
    void keepBody(Level level, BossFixture fixture) {
        Optional<BossRecord> named = fixture.get(bossId).filter(record -> record.alive() && record.materialized());
        if (persistent == null || named.isEmpty()) {
            letBodyGo();
            return;
        }
        BossRecord record = named.get();
        Optional<Entity> body = Satchel.require().egress().getEntity(level, record.bossEntityId());
        if (body.isPresent()) {
            ChunkPos chunk = body.get().chunkPosition();
            heldIn(level).follow(chunk.toLong(), body.get().tickCount);
            if (!chunk.equals(record.bodyChunk())) {
                fixture.CRUD.moveBody(bossId, chunk);
            }
            return;
        }
        if (heldIn(level).look(record.bodyChunk().toLong()) == MobLook.MISSING) {
            replaceMissing(fixture, record);
        }
    }

    // The record and the body are saved apart, so a server crash can leave a record that names a body the save does not
    // have. It is not a loss: no respawn delay, and nothing counted toward the repeat-death cap.
    private void replaceMissing(BossFixture fixture, BossRecord record) {
        OUT.warn("[Boss] keepBody(): the body of bossId=" + Ids.shortId(bossId) + " (entity "
                + Ids.shortId(record.bossEntityId()) + ") is not in chunk " + record.bodyChunk()
                + ", where it was last -- a new one comes at the boss's home.");
        letBodyGo();
        roster.giveUpOnBody(fixture, record);
        askForBody();
    }

    /**
     * Teleports the body to {@code home}, where it forgets the chase, so it doesn't walk straight back out; it picks a
     * target up again as normal. The record's chunk goes first: where home's land is not there yet, the game puts the body
     * out of the level until it is, and {@link #keepBody} then looks for it at home and not where it was.
     */
    void sendHome(BossFixture fixture, Mob body, BlockPos home) {
        fixture.CRUD.moveBody(bossId, new ChunkPos(home));
        body.teleportTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        body.setTarget(null);
        body.getNavigation().stop();
    }

    private HeldMob heldIn(Level level) {
        if (heldBody == null) {
            heldBody = new HeldMob(ServerLandHold.of(level));
        }
        return heldBody;
    }

    /**
     * Lets the body's chunk go: with no body to keep, as the roster drops this {@code Boss}, and as its scope unloads.
     * Does nothing when none is held.
     */
    void letBodyGo() {
        if (heldBody != null) {
            heldBody.release();
        }
    }

    // ------------------------------------------------------------------
    // The base lifecycle -- on the server, one Boss at a time, from the roster's tick
    // ------------------------------------------------------------------

    /**
     * One step of the lifecycle. A record with no position asks the kind's {@code positionReady}, and commits what
     * it answers. A record that is alive, positioned and has no entity waits out its respawn delay and for its chunk
     * to load (a non-forcing check, which a boss that was asked for skips), then has its site prepared and its mob
     * spawned by the kind. Both steps run in one tick, so a boss whose position commits this tick doesn't lose an
     * extra cycle.
     */
    // see wiki frontiermode/architecture/boss/lifecycle § Three questions, three different mechanisms
    void advance(Level level, BossFixture fixture) {
        Optional<BossRecord> recordOpt = fixture.get(bossId);
        if (recordOpt.isEmpty() || !recordOpt.get().alive()) {
            return;
        }
        BossKind kind = BossKinds.get(kindKey).orElseThrow();

        if (!recordOpt.get().positioned()) {
            Optional<BlockPos> ready = kind.positionReady(level, bossId);
            if (ready.isEmpty()) {
                return;
            }
            BlockPos chosen = ready.get();
            fixture.CRUD.finalizePosition(bossId, chosen);
            OUT.info("[Boss] advance(): boss " + Ids.shortId(bossId) + " (kind " + kindKey + ") position finalized at "
                    + chosen.getX() + ", " + chosen.getY() + ", " + chosen.getZ()
                    + ". Will materialize once that chunk is loaded.");

            // The position is committed: tell whoever registered, with the record as it now stands.
            fixture.CRUD.get(bossId).ifPresent(updated -> BossPositionListeners.fire(level, updated));
            recordOpt = fixture.get(bossId);
            if (recordOpt.isEmpty()) {
                return;
            }
        }

        BossRecord record = recordOpt.get();
        if (!record.positioned() || record.materialized()) {
            return;
        }
        // a boss returned here by a loss waits out its respawn delay (or stays suspended at the
        // repeat-death cap). Polled before the isLoaded check so the delay counts real ticks.
        if (respawnReady() == RespawnPoll.WAITING) {
            return;
        }
        BlockPos position = record.position();
        if (!askedFor && !level.isLoaded(position)) {
            return;
        }
        if (trySpawn(level, fixture, position) == MaterializeOutcome.DECLINED) {
            OUT.warn("[Boss] advance(): kind " + kindKey + " declined to spawn bossId=" + Ids.shortId(bossId)
                    + " at " + position + " -- will try again.");
        }
    }

    /**
     * Has the kind prepare the site and, once it is ready, spawn the body: the last steps of the lifecycle, which a
     * forced spawn takes at once. It loads and builds no land, since a kind that needs some gets it itself.
     *
     * @return {@code NOT_READY} while the site is not ready, {@code DECLINED} if the kind spawned nothing, or
     *         {@code SPAWNED}
     */
    MaterializeOutcome trySpawn(Level level, BossFixture fixture, BlockPos position) {
        BossKind kind = BossKinds.get(kindKey).orElseThrow();
        if (kind.prepareSite(level, bossId, position) == SiteOutcome.WAIT) {
            return MaterializeOutcome.NOT_READY;
        }
        askedFor = false;
        Optional<Spawned> spawned = kind.spawn(level, bossId, position);
        if (spawned.isEmpty()) {
            return MaterializeOutcome.DECLINED;
        }
        roster.materialized(this, fixture, spawned.get());
        return MaterializeOutcome.SPAWNED;
    }

    /**
     * A new body materialized: its tally starts at zero, its death has not been settled, it carries this boss's id, a
     * boss that has the {@code Persistent} ability makes the body persistent, and a body whose kind stays on Peaceful
     * carries that mark, so the despawn check can answer from the body alone.
     */
    void onMaterialized(Mob mob) {
        playerDamage = 0.0;
        deathHandled = false;
        BossData.writeBossId(mob, bossId);
        if (persistent != null) {
            persistent.onMaterialized(mob);
        }
        if (BossKinds.get(kindKey).map(BossKind::staysOnPeaceful).orElse(false)) {
            BossData.markStaysOnPeaceful(mob);
        }
    }

    // ------------------------------------------------------------------
    // The endings -- on the server
    // ------------------------------------------------------------------

    /**
     * A given defeat: moves {@code body} to {@code at} and kills it through vanilla's own death, credited to
     * {@code player}, so vanilla drops what the body drops to a player's kill. The death is settled by
     * {@link #onDeath} inside the kill, which asks no judgement of it.
     */
    // see wiki frontiermode/architecture/boss/lifecycle § What counts as a defeat
    DefeatOutcome give(Mob body, Player player, BlockPos at) {
        giver = player;
        givenOutcome = null;
        body.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        body.setLastHurtByPlayer(player);
        body.kill();
        DefeatOutcome outcome = givenOutcome;
        giver = null;
        givenOutcome = null;
        return outcome != null ? outcome : new DefeatOutcome(false, "its body did not die.");
    }

    /**
     * A death is settled at the death, once, at the top of the combat path before {@code markDefeated}. The kind
     * judges it: a defeat marks the record defeated, schedules the flush and calls the kind's {@code onDefeat},
     * after which a transient boss drops its record; a death that is not a defeat is a loss. A second death event
     * for one death is a no-op ({@code markDefeated} and {@code dematerialize} refuse it). A given defeat's death
     * is not judged: the defeat is the kind's own.
     */
    // see wiki frontiermode/architecture/boss/lifecycle § Player credit and non-player death
    void onDeath(Mob dying) {
        Level level = dying.level();
        Optional<BossFixture> fixtureOpt = BossAPI.bosses(level);
        if (fixtureOpt.isEmpty()) {
            OUT.warn("[Boss] onDeath(): BossFixture not available for level " + level.dimension().location()
                    + " -- can't settle bossId=" + bossId + ".");
            return;
        }
        BossFixture fixture = fixtureOpt.get();
        deathHandled = true;

        // vanilla's own kill credit -- the player who last damaged the mob, still set only while
        // vanilla's 100-tick (5 s) window is open; a tamed pet's hit credits its online owner.
        boolean given = giver != null;
        Player credited = given ? giver : dying.getKillCredit() instanceof Player player ? player : null;

        BossKind kind = BossKinds.get(kindKey).orElseThrow();
        DeathVerdict verdict = given ? DeathVerdict.DEFEAT : kind.judgeDeath(level, bossId, new BossDeath(
                credited != null, playerDamage, dying.getMaxHealth(), dying.blockPosition()));

        if (verdict == DeathVerdict.LOSS) {
            lose(fixture, "died with no player credit at " + dying.blockPosition());
            return;
        }

        if (fixture.CRUD.markDefeated(bossId) != RecordChange.DONE) {
            return;
        }
        clearRespawnState();
        roster.scheduleFlush();
        DefeatOutcome outcome = kind.onDefeat(level, bossId, dying.blockPosition(), Optional.of(dying),
                Optional.ofNullable(credited), given ? DefeatCause.GIVEN : DefeatCause.DEATH);
        if (given) {
            givenOutcome = outcome;
        }
        dropIfTransient(fixture, "was defeated");
    }

    /**
     * A loss: no defeat, no payout. A boss with the {@code Persistent} ability hands it the loss, which returns
     * the record to unmaterialized for the ordinary lifecycle to respawn; a boss without one is transient and
     * drops its record.
     */
    private void lose(BossFixture fixture, String why) {
        if (persistent != null) {
            persistent.onLoss(fixture, why);
            return;
        }
        dropRecord(fixture, why);
    }

    /**
     * After a defeat, forced or in combat: a transient boss (one with no {@code Persistent}) drops its record. The
     * {@code Boss} is marked retiring first, as {@code removeBoss} does, so a later leave for the same body is not
     * a second loss. No body is discarded: it is already gone or leaving, and a changed-level copy is dismissed by
     * the leave handling before this runs. The kind's {@code onRemoved} runs through the fixture, and the roster
     * drops this {@code Boss} on its next reconcile.
     */
    // see wiki frontiermode/architecture/boss/lifecycle § How a boss ends
    void dropIfTransient(BossFixture fixture, String why) {
        if (persistent == null) {
            dropRecord(fixture, why);
        }
    }

    // Marks the Boss retiring, removes its base record and flushes; see dropIfTransient for when.
    private void dropRecord(BossFixture fixture, String why) {
        retire();
        if (fixture.CRUD.remove(bossId) == RecordChange.DONE) {
            roster.scheduleFlush();
            OUT.info("[Boss] dropRecord(): bossId=" + Ids.shortId(bossId) + " " + why
                    + " -- not Persistent, record removed.");
        }
    }

    @Override
    public void onAttach(ScopeInfo info) {
        MobScope scope = info.scopeAs();
        mob = scope.mob();
        // The tally saved with the body, so a chunk unload, a quit and a restart keep it.
        playerDamage = BossData.playerDamage(mob);

        // A defeated record whose body loads (a forced defeat while it was unloaded) leaves in a puff; the
        // record keeps naming the dead body, and the roster stops holding interest in it.
        Level level = mob.level();
        boolean defeated = BossAPI.bosses(level).flatMap(fixture -> fixture.get(bossId))
                .map(record -> !record.alive()).orElse(false);
        if (defeated) {
            Dismissal.dismiss(mob);
            roster.endInterest(bossId, mob.getUUID());
        }
    }

    @Override
    public void onDetach(ScopeInfo info) {
        // A respawned body may have attached this Boss to its own scope before the old scope detaches.
        if (mob == ((MobScope) info.scope()).mob()) {
            mob = null;
            // The durable copy stays with the body; this reads as zero until a body attaches.
            playerDamage = 0.0;
        }
    }

    /**
     * The endings that are not deaths. {@code KILLED}: nothing if the death was handled, otherwise a loss.
     * {@code DISCARDED}: nothing if the boss is retiring or its record is gone or defeated, otherwise a loss.
     * {@code CHANGED_LEVEL}: a loss, and the copy in the destination level is discarded. {@code UNLOADED} and
     * {@code UNKNOWN}: nothing. A terminal reason ends the roster's interest.
     */
    // see wiki frontiermode/architecture/boss/lifecycle § How a boss ends
    @Override
    public void onLeave(ScopeInfo info, LeaveReason reason) {
        if (reason == null) {
            return;
        }
        Mob leaving = ((MobScope) info.scope()).mob();
        Level level = leaving.level();
        UUID entityId = leaving.getUUID();
        switch (reason) {
            case KILLED -> {
                if (!deathHandled) {
                    loseOnLeave(level, entityId, "was killed with no death event");
                }
                roster.endInterest(bossId, entityId);
            }
            case DISCARDED -> {
                if (!retiring && recordAlive(level)) {
                    loseOnLeave(level, entityId, "was discarded");
                }
                roster.endInterest(bossId, entityId);
            }
            case CHANGED_LEVEL -> {
                loseOnLeave(level, entityId, "changed level");
                dismissCopyElsewhere(leaving, level);
                roster.endInterest(bossId, entityId);
            }
            default -> {
                // UNLOADED and UNKNOWN: a chunk unload keeps the record, and the boss re-attaches when the
                // chunk returns.
            }
        }
    }

    private boolean recordAlive(Level level) {
        return BossAPI.bosses(level).flatMap(fixture -> fixture.get(bossId)).map(BossRecord::alive).orElse(false);
    }

    /**
     * A leave is a loss only for the body the record still names: a body that left after the record had
     * already moved on to a respawned one is not this boss's current one.
     */
    private void loseOnLeave(Level level, UUID entityId, String why) {
        BossAPI.bosses(level).ifPresent(fixture -> {
            boolean current = fixture.get(bossId).map(record -> entityId.equals(record.bossEntityId())).orElse(false);
            if (current) {
                lose(fixture, why);
            }
        });
    }

    /**
     * A boss lives with its level. Vanilla creates the copy in the destination with the same UUID and adds it
     * before it removes the original, so the copy exists when the leave is reported: look the UUID up in every
     * other level and dismiss it.
     */
    private void dismissCopyElsewhere(Mob original, Level originLevel) {
        if (original.getServer() == null) {
            return;
        }
        for (Level other : original.getServer().getAllLevels()) {
            if (other == originLevel) {
                continue;
            }
            Satchel.require().egress().getEntity(other, original.getUUID())
                    .ifPresent(copy -> {
                        if (copy instanceof Mob copyMob) {
                            Dismissal.dismiss(copyMob);
                        }
                    });
        }
    }
}
