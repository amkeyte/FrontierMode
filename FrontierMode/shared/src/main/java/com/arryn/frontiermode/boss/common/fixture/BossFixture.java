package com.arryn.frontiermode.boss.common.fixture;

import com.arryn.frontiermode.boss.common.BossCreation;
import com.arryn.frontiermode.boss.common.BossKind;
import com.arryn.frontiermode.boss.common.BossKinds;
import com.arryn.frontiermode.boss.common.CreateOutcome;
import com.arryn.frontiermode.boss.common.bundle.BossBundle;
import com.arryn.frontiermode.core.RecordChange;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.fixture.SatchelFixture;
import com.arryn.satchel.common.util.Ids;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * A level's base {@link BossRecord}s, persisted and networked: the one durable record of which bosses there
 * are. It lives in {@link com.arryn.frontiermode.boss.common.bundle.BossBundle}. The client receives the
 * fixture as full-state parcels and runs the same code over it; every mutation is the server's
 * ({@code Satchel.requireServer()}), and the ones a client reads push promptly instead of waiting out
 * Satchel's sync interval.
 *
 * <p>A kind that keeps a record of its own (the Keeper's {@code KeeperRecord}) keeps it in its own module and
 * bundle under the same {@code bossId}; {@link #create} and {@link #remove} reach it through the kind's hooks.
 *
 * <p>The {@link #CRUD} and {@link #INFO} facets forward to this fixture's own methods, which are public too:
 * many callers hold the fixture itself, from {@code BossAPI.bosses(Level)}.
 */
// see wiki frontiermode/architecture/boss/model § BossFixture and its bundle
public final class BossFixture extends SatchelFixture {

    private static final String KEY_BOSSES = "bosses";

    /** Lookups and changes. Also from {@code BossAPI.CRUD(Level)}. */
    public final BossCrudFacet CRUD = new BossCrudFacet(this);

    /** Queries by stage. Also from {@code BossAPI.INFO(Level)}. */
    public final BossInfoFacet INFO = new BossInfoFacet(this);

    private final List<BossRecord> bosses = new ArrayList<>();

    public BossFixture() {
        registerCustom(
                KEY_BOSSES,
                this::saveBosses,
                this::loadBosses
        );
    }

    private void saveBosses(CompoundTag root) {
        Satchel.requireServer();

        ListTag list = new ListTag();
        for (BossRecord record : bosses) {
            list.add(saveBoss(record));
        }
        root.put(KEY_BOSSES, list);
    }

    private void loadBosses(CompoundTag root) {
        bosses.clear();
        if (!root.contains(KEY_BOSSES, Tag.TAG_LIST)) {
            return;
        }

        ListTag list = root.getList(KEY_BOSSES, Tag.TAG_COMPOUND);
        for (Tag t : list) {
            bosses.add(loadBoss((CompoundTag) t));
        }
    }

    private static CompoundTag saveBoss(BossRecord r) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("bossId", r.bossId());
        tag.putString("kind", r.kind());
        tag.putBoolean("hasPosition", r.position() != null);
        if (r.position() != null) {
            tag.putInt("x", r.position().getX());
            tag.putInt("y", r.position().getY());
            tag.putInt("z", r.position().getZ());
        }
        tag.putBoolean("hasEntity", r.bossEntityId() != null);
        if (r.bossEntityId() != null) {
            tag.putUUID("bossEntityId", r.bossEntityId());
            tag.putLong("bodyChunk", r.bodyChunk().toLong());
        }
        tag.putBoolean("alive", r.alive());
        tag.putFloat("scale", r.scale());
        return tag;
    }

    private static BossRecord loadBoss(CompoundTag tag) {
        BlockPos position = tag.getBoolean("hasPosition")
                ? new BlockPos(tag.getInt("x"), tag.getInt("y"), tag.getInt("z"))
                : null;
        boolean hasEntity = tag.getBoolean("hasEntity");
        UUID entityId = hasEntity ? tag.getUUID("bossEntityId") : null;
        ChunkPos bodyChunk = hasEntity ? new ChunkPos(tag.getLong("bodyChunk")) : null;
        return new BossRecord(
                tag.getUUID("bossId"),
                tag.getString("kind"),
                position,
                entityId,
                bodyChunk,
                tag.getBoolean("alive"),
                tag.getFloat("scale")
        );
    }

    @Override
    public void onLoaded() {
        super.onLoaded();
        OUT.info("[Boss] onLoaded(): Bosses loaded: " + bosses.size());
    }

    // ------------------------------------------------------------------
    // Queries
    // ------------------------------------------------------------------

    /**
     * Every record, as a copy. {@code /boss defeat @all} runs a defeat for each record of the list it is given, and a
     * Keeper's defeat adds the next Keeper's record while that loop runs. Over a live list that would throw a
     * {@code ConcurrentModificationException}.
     */
    public List<BossRecord> all() {
        return List.copyOf(bosses);
    }

    public Optional<BossRecord> get(UUID bossId) {
        return bosses.stream()
                .filter(r -> r.bossId().equals(bossId))
                .findFirst();
    }

    /** The living records with a position and no body: positioned, not yet materialized. */
    // see wiki frontiermode/architecture/boss/lifecycle § Three questions, three different mechanisms
    public List<BossRecord> unmaterialized() {
        return bosses.stream()
                .filter(r -> r.alive() && r.positioned() && !r.materialized())
                .toList();
    }

    /**
     * The living records with no position yet, the stage before {@link #unmaterialized()}. The kind may take many ticks
     * to find one.
     */
    // see wiki frontiermode/architecture/boss/lifecycle § Three questions, three different mechanisms
    public List<BossRecord> unpositioned() {
        return bosses.stream()
                .filter(r -> r.alive() && !r.positioned())
                .toList();
    }

    // ------------------------------------------------------------------
    // Mutations
    // ------------------------------------------------------------------

    /**
     * Marks the fixture dirty and pushes it to clients now instead of waiting out Satchel's sync
     * interval. Satchel skips a push with nobody in the dimension.
     */
    private void changed() {
        markDirty();
        getBundle().forceSync();
    }

    private Level level() {
        return ((BossBundle) getBundle()).level();
    }

    /**
     * Creates a boss of kind {@code kindKey}: writes the base record, then calls the kind's
     * {@link BossKind#onCreate}, which writes the kind's own record from {@code args}, in one call. Position
     * starts unset; see {@link #finalizePosition}.
     *
     * <p>Rejects an unknown kind, and a kind that refuses its arguments (the Keeper refuses {@code layer < 1}),
     * with a logged {@code OUT.warn} and an empty return; a rejected create leaves neither record behind.
     */
    // see wiki frontiermode/architecture/boss/model § Creation is one operation; removal runs the other way
    public Optional<BossRecord> create(String kindKey, BossCreation args) {
        Satchel.requireServer();
        Objects.requireNonNull(args, "args");

        Optional<BossKind> kindOpt = BossKinds.get(kindKey);
        if (kindOpt.isEmpty()) {
            OUT.warn("[Boss] create(): rejected -- no boss kind is registered under \"" + kindKey + "\".");
            return Optional.empty();
        }

        BossRecord record = new BossRecord(UUID.randomUUID(), kindKey, null, null, null, true, 1.0F);
        bosses.add(record);
        if (kindOpt.get().onCreate(level(), record.bossId(), args) != CreateOutcome.CREATED) {
            bosses.remove(record);
            return Optional.empty();
        }

        changed();
        return Optional.of(record);
    }

    /**
     * Commits an unpositioned record's {@code position}, once the kind says it is final. A record that has
     * one already keeps it, and the answer is {@link RecordChange#WRONG_STATE}.
     */
    public RecordChange finalizePosition(UUID bossId, BlockPos resolvedPosition) {
        Satchel.requireServer();
        Objects.requireNonNull(resolvedPosition, "resolvedPosition");

        Optional<BossRecord> existing = get(bossId);
        if (existing.isEmpty()) {
            OUT.warn("[Boss] finalizePosition(): no record for bossId=" + Ids.shortId(bossId) + " -- ignoring.");
            return RecordChange.NO_RECORD;
        }

        BossRecord record = existing.get();
        if (record.positioned()) {
            OUT.warn("[Boss] finalizePosition(): bossId=" + Ids.shortId(bossId) + " already has a finalized"
                    + " position (" + record.position() + ") -- ignoring.");
            return RecordChange.WRONG_STATE;
        }

        BossRecord updated = record.finalizedAt(resolvedPosition);
        bosses.removeIf(r -> r.bossId().equals(bossId));
        bosses.add(updated);
        changed();
        return RecordChange.DONE;
    }

    /**
     * Records materialization: the vanilla mob has been spawned at a resolved ground position, in
     * {@code bodyChunk}, at the kind's body size {@code scale}. Replaces the record in place (records are
     * immutable), removing it and adding the changed one back.
     *
     * @return {@link RecordChange#DONE} only if the record existed, was unmaterialized, and is now
     *         materialized with that scale; {@code NO_RECORD} or {@code WRONG_STATE} (already materialized) otherwise
     */
    public RecordChange materialize(UUID bossId, UUID entityId, ChunkPos bodyChunk, float scale) {
        Satchel.requireServer();

        Optional<BossRecord> existing = get(bossId);
        if (existing.isEmpty()) {
            OUT.warn("[Boss] materialize(): no record for bossId=" + Ids.shortId(bossId) + " -- ignoring.");
            return RecordChange.NO_RECORD;
        }

        BossRecord record = existing.get();
        if (record.materialized()) {
            // A second body for a live record would orphan the first.
            OUT.warn("[Boss] materialize(): bossId=" + Ids.shortId(bossId) + " is already materialized"
                    + " (entity " + Ids.shortId(record.bossEntityId()) + ") -- ignoring.");
            return RecordChange.WRONG_STATE;
        }

        // The position was committed by finalizePosition(); all that is new is that the body exists.
        BossRecord updated = record.materializedAt(entityId, bodyChunk, scale);
        bosses.removeIf(r -> r.bossId().equals(bossId));
        bosses.add(updated);
        changed();
        return RecordChange.DONE;
    }

    /**
     * Records that the body has moved to {@code chunk}. Marks the fixture for saving and pushes nothing: no client
     * reads the chunk, and a boss in a fight changes it often. The record keeps its place in the list, since the
     * {@code /boss} selectors number the records by it.
     *
     * @return {@link RecordChange#DONE} if the record existed and names a body; {@code NO_RECORD} or
     *         {@code WRONG_STATE} (unmaterialized) otherwise
     */
    // see wiki frontiermode/architecture/boss/held-bodies § What the record remembers
    public RecordChange moveBody(UUID bossId, ChunkPos chunk) {
        Satchel.requireServer();

        Optional<BossRecord> existing = get(bossId);
        if (existing.isEmpty()) {
            OUT.warn("[Boss] moveBody(): no record for bossId=" + Ids.shortId(bossId) + " -- ignoring.");
            return RecordChange.NO_RECORD;
        }

        BossRecord record = existing.get();
        if (!record.materialized()) {
            OUT.warn("[Boss] moveBody(): bossId=" + Ids.shortId(bossId) + " is not materialized -- ignoring.");
            return RecordChange.WRONG_STATE;
        }

        bosses.set(bosses.indexOf(record), record.movedTo(chunk));
        markDirty();
        return RecordChange.DONE;
    }

    /**
     * Returns a materialized, alive record to unmaterialized by clearing {@code bossEntityId} and
     * {@code bodyChunk} and nothing else. The ordinary materialization tick then respawns the boss at
     * {@code position} through the same path as any first materialization. A missing, defeated or
     * unmaterialized record is warned about and left alone, so a second death event for one death does
     * nothing.
     *
     * @return {@link RecordChange#DONE} if the record existed, was alive, and was materialized and now isn't;
     *         {@code NO_RECORD}, or {@code WRONG_STATE} for a defeated or unmaterialized record, otherwise
     */
    // see wiki frontiermode/architecture/boss/lifecycle § Player credit and non-player death
    public RecordChange dematerialize(UUID bossId) {
        Satchel.requireServer();

        Optional<BossRecord> existing = get(bossId);
        if (existing.isEmpty()) {
            OUT.warn("[Boss] dematerialize(): no record for bossId=" + Ids.shortId(bossId) + " -- ignoring.");
            return RecordChange.NO_RECORD;
        }

        BossRecord record = existing.get();
        if (!record.alive()) {
            OUT.warn("[Boss] dematerialize(): bossId=" + Ids.shortId(bossId) + " is already defeated -- ignoring.");
            return RecordChange.WRONG_STATE;
        }
        if (!record.materialized()) {
            OUT.warn("[Boss] dematerialize(): bossId=" + Ids.shortId(bossId) + " is not materialized -- ignoring.");
            return RecordChange.WRONG_STATE;
        }

        BossRecord updated = record.dematerialized();
        bosses.removeIf(r -> r.bossId().equals(bossId));
        bosses.add(updated);
        changed();
        return RecordChange.DONE;
    }

    /**
     * Marks a boss record defeated: {@code alive} becomes false. Replaces the record (records are immutable), removing
     * it and adding the changed one back.
     * @return {@link RecordChange#DONE} if the record existed and was alive; {@code NO_RECORD} or {@code WRONG_STATE}
     * (already defeated) otherwise
     */
    public RecordChange markDefeated(UUID bossId) {
        Satchel.requireServer();

        Optional<BossRecord> existing = get(bossId);
        if (existing.isEmpty()) {
            OUT.warn("[Boss] markDefeated(): no record for bossId=" + Ids.shortId(bossId) + " -- ignoring.");
            return RecordChange.NO_RECORD;
        }

        BossRecord record = existing.get();
        if (!record.alive()) {
            // Refused, so that forcing a defeat twice does not run the kind's cascade twice (boss/model.md § Mutation
            // validation boundary).
            OUT.warn("[Boss] markDefeated(): bossId=" + Ids.shortId(bossId) + " is already defeated -- ignoring.");
            return RecordChange.WRONG_STATE;
        }

        BossRecord updated = record.defeated();
        bosses.removeIf(r -> r.bossId().equals(bossId));
        bosses.add(updated);
        changed();
        return RecordChange.DONE;
    }

    /**
     * Deletes a boss record outright (backing {@code /boss delete}, reached through
     * {@link com.arryn.frontiermode.boss.BossAPI#removeBoss}), then announces the removal to the record's kind
     * ({@link BossKind#onRemoved}), which drops its own record. Nothing here touches the body: the caller
     * discards a loaded one, whose mob scope then ends by itself, and one that was not loaded is removed when it
     * next loads.
     *
     * @return {@link RecordChange#DONE} if a record with this id existed and was removed;
     *         {@link RecordChange#NO_RECORD} if there was nothing to remove, which is not an error.
     */
    // see wiki frontiermode/architecture/boss/held-bodies § An extra body
    public RecordChange remove(UUID bossId) {
        Satchel.requireServer();

        Optional<BossRecord> existing = get(bossId);
        if (existing.isEmpty()) {
            return RecordChange.NO_RECORD;
        }

        bosses.removeIf(r -> r.bossId().equals(bossId));
        changed();

        Optional<BossKind> kindOpt = BossKinds.get(existing.get().kind());
        if (kindOpt.isEmpty()) {
            OUT.warn("[Boss] remove(): bossId=" + Ids.shortId(bossId) + " names kind \"" + existing.get().kind()
                    + "\", which is not registered -- no kind record to drop.");
        } else {
            kindOpt.get().onRemoved(level(), bossId);
        }
        return RecordChange.DONE;
    }
}
