package com.arryn.frontiermode.sentinel.common.fixture;

import com.arryn.satchel.common.fixture.SatchelFixture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * What clients know of the Sentinels: {@code {mobUuid, scale}} for each one present in the level. It carries no
 * position and no {@code bossId}: Sentinels gather around their boss, so a client that could pair one with the other
 * would learn more than the trail is meant to give away.
 *
 * <p>The server writes it as presence adopts and drops a Sentinel, and the client's copy is filled from Satchel's
 * parcel. Networked and not saved ({@code SentinelBundle}).
 *
 * <p>A change is pushed at once, but at most once a tick: a writer sets a flag and this fixture's own tick sends it. So
 * a burst of Sentinels joining in one tick costs one push, and a Sentinel reaches clients with its size as it spawns
 * and not a sync interval later.
 */
// see wiki frontiermode/architecture/sentinels/records § SentinelFixture: the synced record
public final class SentinelFixture extends SatchelFixture {

    private static final String KEY_SENTINELS = "sentinels";

    private record Entry(UUID mobUuid, float scale) {
    }

    private final Map<UUID, Entry> entries = new HashMap<>();
    private boolean pushPending;

    // The trail's tuning: level-wide fields the server copies in from its Tunables. The defaults are
    // what a client uses until the first parcel lands.
    private static final String KEY_TRAIL = "trail";
    private int trailIntervalTicks = 4;
    private int trailLifetimeTicks = 30;
    private int trailRadius = 24;
    private int trailParticleCount = 3;

    public SentinelFixture() {
        registerCustom(KEY_SENTINELS, this::saveEntries, this::loadEntries);
        registerCustom(KEY_TRAIL, this::saveTrail, this::loadTrail);
    }

    private void saveEntries(CompoundTag root) {
        ListTag list = new ListTag();
        for (Entry e : entries.values()) {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("mobUuid", e.mobUuid);
            tag.putFloat("scale", e.scale);
            list.add(tag);
        }
        root.put(KEY_SENTINELS, list);
    }

    private void loadEntries(CompoundTag root) {
        entries.clear();
        if (!root.contains(KEY_SENTINELS, Tag.TAG_LIST)) {
            return;
        }
        for (Tag t : root.getList(KEY_SENTINELS, Tag.TAG_COMPOUND)) {
            CompoundTag tag = (CompoundTag) t;
            if (!tag.hasUUID("mobUuid")) {
                continue;
            }
            UUID mobUuid = tag.getUUID("mobUuid");
            entries.put(mobUuid, new Entry(mobUuid, tag.getFloat("scale")));
        }
    }

    private void saveTrail(CompoundTag root) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("interval", trailIntervalTicks);
        tag.putInt("lifetime", trailLifetimeTicks);
        tag.putInt("radius", trailRadius);
        tag.putInt("count", trailParticleCount);
        root.put(KEY_TRAIL, tag);
    }

    private void loadTrail(CompoundTag root) {
        if (!root.contains(KEY_TRAIL, Tag.TAG_COMPOUND)) {
            return;
        }
        CompoundTag tag = root.getCompound(KEY_TRAIL);
        trailIntervalTicks = tag.getInt("interval");
        trailLifetimeTicks = tag.getInt("lifetime");
        trailRadius = tag.getInt("radius");
        trailParticleCount = tag.getInt("count");
    }

    // ── server-side writes ────────────────────────────────────────────────────

    /** Adds the sentinel, or updates its scale. Idempotent: no change, no push. */
    public void add(UUID mobUuid, float scale) {
        Entry existing = entries.get(mobUuid);
        if (existing != null && existing.scale == scale) {
            return;
        }
        entries.put(mobUuid, new Entry(mobUuid, scale));
        changed();
    }

    /** Removes the sentinel. No-op if it was never added. */
    public void remove(UUID mobUuid) {
        if (entries.remove(mobUuid) != null) {
            changed();
        }
    }

    /** Copies the trail's tuning in; a push only when a value actually differs. */
    public void setTrail(int intervalTicks, int lifetimeTicks, int radius, int particleCount) {
        if (intervalTicks == trailIntervalTicks && lifetimeTicks == trailLifetimeTicks && radius == trailRadius
                && particleCount == trailParticleCount) {
            return;
        }
        trailIntervalTicks = intervalTicks;
        trailLifetimeTicks = lifetimeTicks;
        trailRadius = radius;
        trailParticleCount = particleCount;
        changed();
    }

    private void changed() {
        markDirty();
        pushPending = true;
    }

    /** Flushes a coalesced push. Server-side only in effect: a client-side sync is a no-op. */
    @Override
    public void onJigTick() {
        if (pushPending) {
            pushPending = false;
            getBundle().forceSync();
        }
    }

    // ── reads (either side) ───────────────────────────────────────────────────

    /** True if {@code mobUuid} is a sentinel currently present. */
    public boolean isSentinel(UUID mobUuid) {
        return entries.containsKey(mobUuid);
    }

    /** The sentinel's size multiplier, or {@code 1.0} if {@code mobUuid} isn't a known sentinel. */
    public float scaleOf(UUID mobUuid) {
        Entry e = entries.get(mobUuid);
        return e == null ? 1.0F : e.scale;
    }

    public int trailIntervalTicks() {
        return trailIntervalTicks;
    }

    public int trailLifetimeTicks() {
        return trailLifetimeTicks;
    }

    public int trailRadius() {
        return trailRadius;
    }

    public int trailParticleCount() {
        return trailParticleCount;
    }
}
