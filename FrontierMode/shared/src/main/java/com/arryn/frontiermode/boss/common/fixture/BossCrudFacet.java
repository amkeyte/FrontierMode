package com.arryn.frontiermode.boss.common.fixture;

import com.arryn.frontiermode.boss.common.BossCreation;
import com.arryn.frontiermode.core.RecordChange;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The boss records' lookups and changes: create, find, commit a position, materialize, defeat, remove. Each method
 * forwards to the {@link BossFixture} method of the same name, which does the checking. Reached through
 * {@code BossAPI.CRUD(Level)}.
 */
public class BossCrudFacet {
    private final BossFixture fixture;

    BossCrudFacet(BossFixture fixture) {
        this.fixture = fixture;
    }

    /**
     * See {@link BossFixture#create(String, BossCreation)}.
     */
    public Optional<BossRecord> create(String kindKey, BossCreation args) {
        return fixture.create(kindKey, args);
    }

    /**
     * See {@link BossFixture#get(UUID)}.
     */
    public Optional<BossRecord> get(UUID bossId) {
        return fixture.get(bossId);
    }

    /**
     * See {@link BossFixture#finalizePosition(UUID, BlockPos)}.
     *
     * <p>[Arryn] examine why the Result value is never used.
     *
     */
    @SuppressWarnings("UnusedReturnValue")
    public RecordChange finalizePosition(UUID bossId, BlockPos resolvedPosition) {
        return fixture.finalizePosition(bossId, resolvedPosition);
    }

    /**
     * See {@link BossFixture#materialize(UUID, UUID, ChunkPos, float)}.
     *
     * <p>[Arryn] examine why the Result value is never used.
     *
     */
    @SuppressWarnings("UnusedReturnValue")
    public RecordChange materialize(UUID bossId, UUID entityId, ChunkPos bodyChunk, float scale) {
        return fixture.materialize(bossId, entityId, bodyChunk, scale);
    }

    /**
     * See {@link BossFixture#moveBody(UUID, ChunkPos)}.
     */
    public RecordChange moveBody(UUID bossId, ChunkPos chunk) {
        return fixture.moveBody(bossId, chunk);
    }

    /**
     * See {@link BossFixture#dematerialize(UUID)}.
     */
    public RecordChange dematerialize(UUID bossId) {
        return fixture.dematerialize(bossId);
    }

    /**
     * See {@link BossFixture#markDefeated(UUID)}.
     */
    public RecordChange markDefeated(UUID bossId) {
        return fixture.markDefeated(bossId);
    }

    /**
     * See {@link BossFixture#remove(UUID)}.
     */
    public RecordChange remove(UUID bossId) {
        return fixture.remove(bossId);
    }

    /**
     * See {@link BossFixture#all()}.
     */
    public List<BossRecord> all() {
        return fixture.all();
    }
}
