package com.arryn.frontiermode.boss.common.fixture;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The base record of a boss, immutable, held by {@link BossFixture}. Every boss has one. A kind that needs more keeps
 * a record of its own, in its own module and bundle, under the same {@code bossId}; nothing here names a Border, a
 * layer or a path position.
 *
 * <p><b>{@code position} is nullable</b>: unset until the kind says it is final. <b>{@code bossEntityId} is
 * nullable</b>: unset until the mob is placed, and again after a non-player death. {@code bodyChunk} is the chunk that
 * mob was last in, set and unset with {@code bossEntityId}. {@code alive} is false once defeated. {@code scale} is the
 * body size multiplier, 1.0 until the kind sets it at materialize; the server's hitbox and the client's hitbox and
 * render both read it.
 */
// see wiki frontiermode/architecture/boss/model § The base record, wiki frontiermode/architecture/boss/held-bodies
public final class BossRecord {

    private final UUID bossId;
    private final String kind;
    private final BlockPos position; // nullable until finalized
    private final UUID bossEntityId; // nullable until materialized
    private final ChunkPos bodyChunk; // nullable with bossEntityId
    private final boolean alive;
    private final float scale;

    public BossRecord(
            UUID bossId,
            String kind,
            BlockPos position,
            UUID bossEntityId,
            ChunkPos bodyChunk,
            boolean alive,
            float scale
    ) {
        this.bossId = Objects.requireNonNull(bossId, "bossId");
        this.kind = Objects.requireNonNull(kind, "kind");
        this.position = position; // nullable
        this.bossEntityId = bossEntityId; // nullable
        this.bodyChunk = bodyChunk; // nullable
        this.alive = alive;
        this.scale = scale;
    }

    public UUID bossId() {
        return bossId;
    }

    /** The last eight characters of the id, for text a player reads. */
    public String displayBossId() {
        String bStr = bossId.toString();
        return bStr.substring(bStr.length() - 8);
    }

    /** The key of the {@code BossKind} that owns this boss. */
    public String kind() {
        return kind;
    }

    /** Null until the kind says it is final. Ask {@link #positioned()} first. */
    public BlockPos position() {
        return position;
    }

    /** The entity id of the boss's body, null while it has none. Ask {@link #materialized()} first. */
    public UUID bossEntityId() {
        return bossEntityId;
    }

    /** The chunk the body was last in, null while there is none. Kept for the server: no client reads it. */
    public ChunkPos bodyChunk() {
        return bodyChunk;
    }

    public boolean alive() {
        return alive;
    }

    /** The body size multiplier: 1.0 until the kind sets it at {@link #materializedAt}. */
    public float scale() {
        return scale;
    }

    public boolean positioned() {
        return position != null;
    }

    public boolean materialized() {
        return bossEntityId != null;
    }

    /**
     * Whether a body that carries a boss's id is not that boss's own: there is no record under the id, or it names
     * another body or none. A defeated record goes on naming its dead body, which is its own.
     *
     * @param record the record under the id the body carries, in the level the body is in
     */
    // see wiki frontiermode/architecture/boss/held-bodies § An extra body
    public static boolean isExtra(Optional<BossRecord> record, UUID entityId) {
        return record.map(r -> !entityId.equals(r.bossEntityId())).orElse(true);
    }

    /**
     * Returns a copy of this record with {@code position} set to {@code resolvedPosition}, the step that
     * commits a position. The caller ({@code BossFixture.finalizePosition}) rejects a record that already has
     * one; this method just performs the copy.
     */
    public BossRecord finalizedAt(BlockPos resolvedPosition) {
        return new BossRecord(
                bossId,
                kind,
                Objects.requireNonNull(resolvedPosition, "resolvedPosition"),
                bossEntityId,
                bodyChunk,
                alive,
                scale
        );
    }

    /**
     * Returns a copy of this record with {@code bossEntityId}, {@code bodyChunk} and {@code scale} set: the vanilla mob
     * has spawned at this record's already-finalized {@code position}, at the kind's body size.
     */
    public BossRecord materializedAt(UUID entityId, ChunkPos chunk, float scale) {
        return new BossRecord(
                bossId,
                kind,
                position,
                Objects.requireNonNull(entityId, "entityId"),
                Objects.requireNonNull(chunk, "chunk"),
                alive,
                scale
        );
    }

    /** Returns a copy of this record with {@code bodyChunk} set to {@code chunk}: the body has moved to another chunk. */
    public BossRecord movedTo(ChunkPos chunk) {
        return new BossRecord(
                bossId,
                kind,
                position,
                bossEntityId,
                Objects.requireNonNull(chunk, "chunk"),
                alive,
                scale
        );
    }

    /**
     * Returns a copy of this record with {@code bossEntityId} and {@code bodyChunk} cleared, the inverse of
     * {@link #materializedAt} for a boss that goes back to unmaterialized. {@code alive}, {@code position} and
     * {@code scale} are unchanged.
     */
    public BossRecord dematerialized() {
        return new BossRecord(
                bossId,
                kind,
                position,
                null,
                null,
                alive,
                scale
        );
    }

    /**
     * Returns a copy of this record with {@code alive} set to {@code false}, the defeat transition. Everything
     * else is unchanged.
     */
    public BossRecord defeated() {
        return new BossRecord(
                bossId,
                kind,
                position,
                bossEntityId,
                bodyChunk,
                false,
                scale
        );
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof BossRecord other)) return false;
        return bossId.equals(other.bossId);
    }

    @Override
    public int hashCode() {
        return bossId.hashCode();
    }
}
