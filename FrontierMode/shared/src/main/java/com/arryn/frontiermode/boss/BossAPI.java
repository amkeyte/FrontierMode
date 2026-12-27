package com.arryn.frontiermode.boss;

import com.arryn.frontiermode.FrontierKeys;
import com.arryn.frontiermode.boss.common.BossKind;
import com.arryn.frontiermode.boss.common.BossKinds;
import com.arryn.frontiermode.boss.common.DefeatCause;
import com.arryn.frontiermode.boss.common.DefeatOutcome;
import com.arryn.frontiermode.boss.common.fixture.BossCrudFacet;
import com.arryn.frontiermode.boss.common.fixture.BossFixture;
import com.arryn.frontiermode.boss.common.fixture.BossInfoFacet;
import com.arryn.frontiermode.boss.common.fixture.BossRecord;
import com.arryn.frontiermode.boss.common.fixture.MaterializeOutcome;
import com.arryn.frontiermode.core.Dismissal;
import com.arryn.frontiermode.core.RecordChange;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.guts.LogicalFoundation;
import com.arryn.satchel.common.jig.guts.SatchelException;
import com.arryn.satchel.common.jig.level.LevelJig;
import com.arryn.satchel.common.jig.level.LevelScope;
import com.arryn.satchel.common.util.Ids;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.UUID;

/**
 * What other modules and the commands call to reach a level's bosses, on either side. Where Satchel or the level's
 * scope is not ready yet, a query answers empty and never throws.
 */
public final class BossAPI {

    private BossAPI() {
    }

    private static LogicalFoundation foundation() {
        return Satchel.require();
    }

    private static LevelJig levelJig() {
        return (LevelJig)
                foundation().requireJigInfo(FrontierKeys.BOSS_JIG).jig;
    }

    public static Optional<BossFixture> bosses(Level level) {
        if (!Satchel.isReady()) {
            OUT.debug("[BossAPI] bosses(): Satchel not ready yet -> Optional.empty level="
                    + level.dimension().location());
            return Optional.empty();
        }

        LevelScope scope = new LevelScope(level);

        // Satchel.tryReadyScopeInfo() resolves the scope info and checks it is ready in one call.
        var infoOpt = Satchel.tryReadyScopeInfo(FrontierKeys.BOSS_JIG, scope);
        if (infoOpt.isEmpty()) {
            OUT.debug("[BossAPI] bosses(): scope not ready -> Optional.empty level="
                    + level.dimension().location());
            return Optional.empty();
        }

        try {
            return levelJig()
                    .getOrCreate(scope, FrontierKeys.BOSS_BUNDLE)
                    .get(FrontierKeys.BOSS);
        } catch (RuntimeException e) {
            throw new SatchelException.AccessFailed(
                    "Failed to resolve BossFixture for level " + level.dimension().location(), e);
        }
    }

    // The two facets, for a caller that needs only one. The fixture itself is reachable too, through bosses(Level).

    public static Optional<BossCrudFacet> CRUD(Level level) {
        return bosses(level).map(f -> f.CRUD);
    }

    public static Optional<BossInfoFacet> INFO(Level level) {
        return bosses(level).map(f -> f.INFO);
    }

    /**
     * Whether the boss is alive; {@code false} for one with no record, and while the level's boss data is not
     * available.
     */
    // see wiki frontiermode/architecture/boss/lifecycle § Aliveness and removal
    public static boolean isBossAlive(Level level, UUID bossId) {
        return bosses(level)
                .flatMap(fixture -> fixture.CRUD.get(bossId))
                .map(BossRecord::alive)
                .orElse(false);
    }

    /**
     * Where {@code bossId} is now: its body's position if the body is loaded, otherwise the record's own. Every compass
     * lock that follows its boss reads it, and the Cairns' pulse. Empty for a boss with no record or no position yet,
     * and while the level's boss data is not available.
     */
    // see wiki frontiermode/architecture/special-compass § Live position resolution
    public static Optional<BlockPos> resolveLivePosition(Level level, UUID bossId) {
        Optional<BossFixture> fixtureOpt = bosses(level);
        if (fixtureOpt.isEmpty()) {
            return Optional.empty();
        }
        Optional<BossRecord> recordOpt = fixtureOpt.get().CRUD.get(bossId);
        if (recordOpt.isEmpty()) {
            return Optional.empty();
        }
        BossRecord record = recordOpt.get();

        if (record.materialized()) {
            Optional<net.minecraft.world.entity.Entity> entityOpt =
                    Satchel.require().egress().getEntity(level, record.bossEntityId());
            if (entityOpt.isPresent()) {
                return Optional.of(entityOpt.get().blockPosition());
            }
        }

        return Optional.ofNullable(record.position());
    }

    /**
     * The level's {@link BossRoster}, or empty while Satchel is not ready or the roster has not seen its
     * first parcel. {@link #bosses(Level)} answers the base records; the roster answers the {@link Boss}es
     * built from the whole entries.
     */
    public static Optional<BossRoster> roster(Level level) {
        if (!Satchel.isReady()) {
            return Optional.empty();
        }
        return Satchel.trinket(FrontierKeys.BOSS_JIG, new LevelScope(level), BossRoster.class);
    }

    /**
     * Has {@code bossId}'s body spawned with nobody near, for {@code /boss mob spawn}. It takes the tick's own
     * path through {@link Boss}, except that it does not wait for somebody to load the position's chunk, works
     * on a record that names a missing body, and clears the respawn state. The server never waits for the land:
     * {@code NOT_READY} means the body comes by itself once its site is ready. An entry that is not whole
     * answers {@code NO_RECORD}, and a defeated record answers {@code DEFEATED} with nothing changed.
     */
    // see wiki frontiermode/architecture/boss/lifecycle § A forced spawn
    public static MaterializeOutcome forceMaterialize(Level level, UUID bossId) {
        Optional<BossFixture> fixtureOpt = bosses(level);
        Optional<BossRoster> rosterOpt = roster(level);
        if (fixtureOpt.isEmpty() || rosterOpt.isEmpty()) {
            OUT.warn("[Boss] forceMaterialize(): BossFixture or roster not available for level "
                    + level.dimension().location() + " -- bossId=" + bossId);
            return MaterializeOutcome.NO_RECORD;
        }
        return rosterOpt.get().forceMaterialize(level, fixtureOpt.get(), bossId);
    }

    /**
     * Removes a boss for an admin ({@code /boss delete}): marks the {@link Boss} retiring, discards its body if
     * that is loaded, then deletes the record through {@link BossCrudFacet#remove(UUID)}, which tells the
     * record's kind (the Keeper's marks the removed record's Border {@code pendingAttach} if it was still on the
     * path).
     *
     * <p>The body is discarded and not killed: a kill is a death, which {@code BossJigHandlers.onBossDied} would
     * settle as a defeat, growing a Border and queuing the next boss for a cleanup. A body that is not loaded is
     * removed when it next loads, since no record names it.
     *
     * @return {@link RecordChange#DONE} if a record with this id existed and was removed;
     *         {@link RecordChange#NO_RECORD} otherwise, including when the level's boss data is not available
     *         yet.
     */
    // see wiki frontiermode/architecture/boss/lifecycle § Aliveness and removal,
    //     wiki frontiermode/architecture/boss/held-bodies § An extra body
    public static RecordChange removeBoss(Level level, UUID bossId) {
        Optional<BossFixture> fixtureOpt = bosses(level);
        if (fixtureOpt.isEmpty()) {
            OUT.warn("[Boss] removeBoss(): BossFixture not available for level "
                    + level.dimension().location() + " -- bossId=" + bossId);
            return RecordChange.NO_RECORD;
        }
        BossFixture fixture = fixtureOpt.get();

        Optional<BossRecord> recordOpt = fixture.CRUD.get(bossId);
        if (recordOpt.isEmpty()) {
            return RecordChange.NO_RECORD;
        }

        // The Boss is marked retiring before its body is discarded, so the generic rule never reads the
        // discard as a loss.
        roster(level).flatMap(roster -> roster.boss(bossId)).ifPresent(Boss::retire);

        // discard() and not kill(): see this method's Javadoc.
        recordOpt
                .filter(BossRecord::materialized)
                .flatMap(record -> Satchel.require().egress().getEntity(level, record.bossEntityId()))
                .ifPresent(Entity::discard);

        return fixture.CRUD.remove(bossId);
    }

    /**
     * Defeats a boss without a fight, for {@code /boss defeat}. The base marks the record defeated, clears the respawn
     * state, dismisses a loaded body, schedules the flush, then calls the kind's {@code onDefeat} with the record's own
     * position, no body and no credited player, and returns its outcome; a boss with no {@code Persistent} then drops
     * its record. It pays no reward, since a command must not be a way to farm loot. Every check comes before the first
     * change, so a refused call leaves the record as it was.
     *
     * @return the kind's outcome, or one that did not go through if the level's boss data is not resolvable yet,
     *         there is no such record, its entry is not whole, it has no position yet, or it is already defeated
     */
    // see wiki frontiermode/architecture/boss/lifecycle § What counts as a defeat,
    //     wiki frontiermode/architecture/boss/presentation § Commands and the Info report
    public static DefeatOutcome forceDefeat(Level level, UUID bossId) {
        Optional<BossFixture> fixtureOpt = bosses(level);
        if (fixtureOpt.isEmpty()) {
            return new DefeatOutcome(false, "boss data is not available for level "
                    + level.dimension().location() + " yet.");
        }
        BossFixture fixture = fixtureOpt.get();

        Optional<BossRecord> recordOpt = fixture.CRUD.get(bossId);
        if (recordOpt.isEmpty()) {
            return new DefeatOutcome(false, "there is no boss record for id " + Ids.shortId(bossId) + ".");
        }
        BossRecord record = recordOpt.get();

        // A Boss exists only for a whole entry (the base record and the kind's own). An entry that is not whole
        // waits, and nothing is defeated from it.
        Optional<Boss> bossOpt = roster(level).flatMap(roster -> roster.boss(bossId));
        if (bossOpt.isEmpty()) {
            return new DefeatOutcome(false, "its entry is not whole yet (the kind's own record is missing) --"
                    + " cannot force-defeat.");
        }
        Boss boss = bossOpt.get();
        BossKind kind = BossKinds.get(record.kind()).orElseThrow();

        // A kind needs a place to defeat the boss at. Asked before markDefeated(), so a refused call changes nothing.
        if (!record.positioned()) {
            return new DefeatOutcome(false, "it has no finalized position yet (still looking for a spot)"
                    + " -- cannot force-defeat.");
        }

        // markDefeated() answers WRONG_STATE for a record already defeated, so a second forced defeat does not run the
        // kind's cascade again.
        if (fixture.CRUD.markDefeated(bossId) != RecordChange.DONE) {
            return new DefeatOutcome(false, "it is already defeated.");
        }

        // A defeat clears the Boss's respawn state, and the dismissal below is the project's own removal of the
        // body, so the Boss is marked retiring first.
        boss.clearRespawnState();
        boss.retire();

        // A forced defeat has no kill, so the boss's body would otherwise stay: it leaves in a puff. discard(), not
        // kill(), so the real-death cascade doesn't re-enter (see removeBoss). One that is unloaded now is
        // dismissed by its Boss when it next attaches.
        if (record.materialized()) {
            Satchel.require().egress().getEntity(level, record.bossEntityId())
                    .ifPresent(entity -> {
                        if (entity instanceof net.minecraft.world.entity.Mob mob) {
                            Dismissal.dismiss(mob);
                        }
                    });
        }

        // The mark is worth saving even when the kind's cascade then does nothing (boss/lifecycle.md § Cascade
        // durability).
        roster(level).ifPresent(BossRoster::scheduleFlush);

        DefeatOutcome outcome = kind.onDefeat(level, bossId, record.position(), Optional.empty(), Optional.empty(),
                DefeatCause.FORCED);
        boss.dropIfTransient(fixture, "was force-defeated");
        return outcome;
    }

    /**
     * A given defeat: ends the boss for {@code player} without a fight. Its body is moved to {@code at} and killed
     * through vanilla's own death, credited to the player, and the kind's {@code onDefeat} runs with
     * {@link DefeatCause#GIVEN}.
     *
     * @return the kind's outcome, or one that did not go through if the level's boss data is not resolvable yet, there
     *         is no such record, its entry is not whole, it has no position yet, it is already defeated, or its body is
     *         not loaded
     */
    // see wiki frontiermode/architecture/boss/lifecycle § What counts as a defeat
    public static DefeatOutcome giveDefeat(Level level, UUID bossId, Player player, BlockPos at) {
        Optional<BossFixture> fixtureOpt = bosses(level);
        if (fixtureOpt.isEmpty()) {
            return new DefeatOutcome(false, "boss data is not available for level "
                    + level.dimension().location() + " yet.");
        }
        Optional<BossRecord> recordOpt = fixtureOpt.get().CRUD.get(bossId);
        if (recordOpt.isEmpty()) {
            return new DefeatOutcome(false, "there is no boss record for id " + Ids.shortId(bossId) + ".");
        }
        Optional<Boss> bossOpt = roster(level).flatMap(roster -> roster.boss(bossId));
        if (bossOpt.isEmpty()) {
            return new DefeatOutcome(false, "its entry is not whole yet (the kind's own record is missing).");
        }
        if (!recordOpt.get().positioned()) {
            return new DefeatOutcome(false, "it has no finalized position yet (still looking for a spot).");
        }
        if (!recordOpt.get().alive()) {
            return new DefeatOutcome(false, "it is already defeated.");
        }
        Optional<Mob> body = bossOpt.get().mob().filter(Mob::isAlive);
        if (body.isEmpty()) {
            return new DefeatOutcome(false, "its body is not loaded.");
        }
        return bossOpt.get().give(body.get(), player, at);
    }
}
