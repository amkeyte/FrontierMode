package com.arryn.frontiermode.boss.common;

import com.arryn.frontiermode.border.common.fixture.Border;
import com.arryn.frontiermode.boss.Boss;
import com.arryn.frontiermode.boss.common.fixture.BossRecord;
import com.arryn.satchel.common.trinket.DynamicTrinket;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;
import java.util.UUID;

/**
 * The strategy a boss's kind supplies: what differs between kinds, while the base record and the
 * {@code Boss} lifecycle supply what does not. A hook takes the {@code Level} so a kind reaches its
 * own fixture and the other modules' APIs, and makes no platform calls itself.
 *
 * <p>A kind that keeps a record of its own writes it in {@link #onCreate} and drops it in
 * {@link #onRemoved}. Registered in {@link BossKinds} by the module that owns the kind.
 */
// see wiki frontiermode/architecture/boss/model § BossKind
public interface BossKind {

    /** The key a base record names this kind by, and {@link BossKinds} registers it under. */
    String key();

    /**
     * Whether a body of {@code type} can belong to this kind. The base asks every kind, through
     * {@link BossKinds#anyBody}, as its cheap gate before any roster lookup: the render and size reads run for every
     * entity, so a type no kind can have bounces first. Must be cheap and must not touch the level.
     */
    boolean canBeBody(EntityType<?> type);

    /**
     * Writes the kind's own record for {@code bossId} from {@code args}. Answers {@link CreateOutcome#CREATED}, or
     * {@link CreateOutcome#REJECTED} when it refused, logged why, and wrote nothing. Throws if {@code args} is not
     * the type this kind declares, which is a programming error.
     */
    CreateOutcome onCreate(Level level, UUID bossId, BossCreation args);

    /**
     * Whether the boss's entry is whole: the kind's own record exists for {@code bossId}, or the kind keeps
     * none. A reader treats an entry that is not whole as not there yet.
     */
    boolean isComplete(Level level, UUID bossId);

    /** The base record for {@code bossId} has just been removed; the kind drops its own record and does the rest of its removal. */
    void onRemoved(Level level, UUID bossId);

    /**
     * The position to commit for {@code bossId}, once the kind says it is final, or empty to wait. Called each
     * tick while the record has no position.
     */
    Optional<BlockPos> positionReady(Level level, UUID bossId);

    /**
     * Prepares the site at {@code position} before the spawn. Called each tick the spawn is due, so it must be
     * idempotent. {@code READY} also means that the position's chunk is loaded, since the spawn follows in the same
     * call and a forced spawn asks with nobody near: a kind that needs land gets it itself, without holding the
     * server, and a kind with nothing to prepare answers {@code READY} only when that chunk is loaded.
     */
    SiteOutcome prepareSite(Level level, UUID bossId, BlockPos position);

    /**
     * Spawns the boss's mob at {@code position} and adds it to the level, returning it with the body size the
     * base stores. Empty if the spawn is declined; the base then materializes nothing and asks again next tick.
     */
    Optional<Spawned> spawn(Level level, UUID bossId, BlockPos position);

    /** Whether a death on the combat path is a defeat. The base asks once, before it marks the record defeated. */
    DeathVerdict judgeDeath(Level level, UUID bossId, BossDeath death);

    /**
     * What a defeat does, for every defeat path, which {@code cause} names. Called after the base has marked the record
     * defeated and scheduled the flush. {@code where} is where the defeat happened: a death location, or for a forced
     * defeat the record's own position. {@code body} is the boss's body, present where it died and empty for a forced
     * defeat (the base has already dismissed it). {@code credited} is the player the defeat is for: the credited one
     * after a fight, the giver of a given defeat, empty for a forced one. The outcome says whether the defeat went
     * through and what to tell whoever asked for it; the combat path ignores it.
     */
    DefeatOutcome onDefeat(Level level, UUID bossId, BlockPos where, Optional<Mob> body,
                           Optional<Player> credited, DefeatCause cause);

    /**
     * Subscribes the kind's mob-side abilities, with their settings, to {@code host}, the dynamic host of the boss's
     * mob scope, on the side this runs on. Called as the scope attaches, after the base has subscribed its own, for a
     * boss whose record is alive. A subscriber lives with the scope, so nothing here is saved.
     */
    // see wiki frontiermode/architecture/boss/abilities § Abilities, wiki frontiermode/architecture/boss § Sides
    void subscribeAbilities(Level level, Boss boss, DynamicTrinket host);

    /**
     * Subscribes the kind's record-side abilities, with their settings, to {@code host}, the dynamic host of the
     * level scope, on the side this runs on. Called by the roster the moment it builds the {@code Boss}, before any
     * lifecycle step, for every {@code Boss} it builds, alive or not: a record's {@code alive} changes while its
     * {@code Boss} exists, and an ability decides for itself what a defeated record means. A subscriber lives with
     * the scope, so nothing here is saved; the roster takes the subscribers back out when it drops the {@code Boss}.
     */
    // see wiki frontiermode/architecture/boss/abilities § Abilities, wiki frontiermode/architecture/boss § Sides
    void subscribeRecordAbilities(Level level, Boss boss, DynamicTrinket host);

    /**
     * Whether this kind's body stays in the world on Peaceful, where vanilla would remove a hostile. For a kind that
     * says yes the base keeps its bodies through Satchel's despawn check, and the kind spawns them with
     * {@code MobSpawns.Setup.BOSS}. The default is a kind whose body does not stay.
     */
    default boolean staysOnPeaceful() {
        return false;
    }

    /**
     * Whether this kind offers {@code /boss attach}, pairing onto an existing Border. A command asks before it calls
     * {@link #attachToBorder}, and answers that the verb does not apply to a kind that says no. The default is a kind
     * that does not offer it.
     */
    default boolean offersAttach() {
        return false;
    }

    /**
     * {@code /boss attach}: creates a record of this kind for an existing Border and clears the Border's pending
     * attach. Only called for a kind that {@link #offersAttach() offers it}; calling it on one that does not is a
     * programming error. Empty means the kind rejected the Border (logged).
     */
    default Optional<BossRecord> attachToBorder(Level level, Border border) {
        throw new UnsupportedOperationException("[Boss] attachToBorder(): kind \"" + key() + "\" does not offer the verb.");
    }
}
