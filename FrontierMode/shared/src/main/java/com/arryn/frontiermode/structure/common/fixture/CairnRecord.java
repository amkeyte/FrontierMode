package com.arryn.frontiermode.structure.common.fixture;

import net.minecraft.core.BlockPos;

import java.util.Objects;
import java.util.UUID;

/**
 * One Cairn, immutable. {@link CairnFixture} holds a flat list of these.
 *
 * <p>A boss can have several Cairns, so a record is identified by its own {@code cairnId}; {@code bossId} says which
 * boss it points at.
 *
 * <p>{@code anchorPos} is null until the Cairn has found and built on its own spot. {@code lastKnownBossPos} starts as
 * the boss's own position and is never null, because a record is created only once that position is settled.
 */
// see wiki frontiermode/architecture/cairn § Data model
public final class CairnRecord {

    private final UUID cairnId;
    private final UUID bossId;
    private final BlockPos anchorPos;
    private final BlockPos lastKnownBossPos;

    public CairnRecord(UUID cairnId, UUID bossId, BlockPos anchorPos, BlockPos lastKnownBossPos) {
        this.cairnId = Objects.requireNonNull(cairnId, "cairnId");
        this.bossId = Objects.requireNonNull(bossId, "bossId");
        this.anchorPos = anchorPos;
        this.lastKnownBossPos = Objects.requireNonNull(lastKnownBossPos, "lastKnownBossPos");
    }

    public UUID cairnId() {
        return cairnId;
    }

    public UUID bossId() {
        return bossId;
    }

    /** The center of the Cairn's pad, or null while it has none. Check {@link #placed()} first. */
    public BlockPos anchorPos() {
        return anchorPos;
    }

    public boolean placed() {
        return anchorPos != null;
    }

    public BlockPos lastKnownBossPos() {
        return lastKnownBossPos;
    }

    public CairnRecord withAnchor(BlockPos newAnchorPos) {
        return new CairnRecord(cairnId, bossId, Objects.requireNonNull(newAnchorPos, "newAnchorPos"), lastKnownBossPos);
    }

    public CairnRecord withLastKnownBossPos(BlockPos newLastKnownBossPos) {
        return new CairnRecord(cairnId, bossId, anchorPos, Objects.requireNonNull(newLastKnownBossPos, "newLastKnownBossPos"));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CairnRecord other)) return false;
        return cairnId.equals(other.cairnId);
    }

    @Override
    public int hashCode() {
        return cairnId.hashCode();
    }
}
