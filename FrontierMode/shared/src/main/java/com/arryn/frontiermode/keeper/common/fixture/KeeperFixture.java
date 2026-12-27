package com.arryn.frontiermode.keeper.common.fixture;

import com.arryn.frontiermode.boss.common.fixture.BossFixture;
import com.arryn.frontiermode.boss.common.fixture.BossRecord;
import com.arryn.frontiermode.core.RecordChange;
import com.arryn.frontiermode.core.SetChange;
import com.arryn.frontiermode.keeper.common.ChimeQueue;
import com.arryn.frontiermode.keeper.common.PadSizes;
import com.arryn.frontiermode.keeper.common.PlacementSearch;
import com.arryn.frontiermode.siting.common.GroundSurvey;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.fixture.SatchelFixture;
import com.arryn.satchel.common.util.Ids;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * The Keeper's own data for one level, persisted and networked, in its own
 * {@link com.arryn.frontiermode.keeper.common.bundle.KeeperBundle} on {@code KEEPER_JIG}: the
 * {@link KeeperRecord}s, the pads that were built, and the {@code pendingAttach} set. It also holds, in memory
 * only, each search for a place, each open ground survey and the pings of a fall still to play. Each record
 * extends the base {@code BossRecord} with the same {@code bossId}; the two live in different bundles, so a
 * client receives them as separate parcels, in either order. Every mutation is the server's
 * ({@code Satchel.requireServer()}).
 *
 * <p>{@code pendingAttach} is the ids of the Borders on the path whose Keeper was removed and that have no new
 * one yet.
 */
// see wiki frontiermode/architecture/keeper § The Keeper record,
//     wiki frontiermode/architecture/keeper/creation § Boss-less path layers and attach,
//     wiki frontiermode/architecture/keeper/pad § The pad record
public final class KeeperFixture extends SatchelFixture {

    private static final String KEY_KEEPERS = "keepers";
    private static final String KEY_PENDING_ATTACH = "pendingAttach";
    private static final String KEY_PADS = "pads";

    private final List<KeeperRecord> records = new ArrayList<>();
    private final Set<UUID> pendingAttach = new HashSet<>();
    private final Map<BlockPos, PadRecord> pads = new LinkedHashMap<>();

    // The search for a place of each Keeper record with no position yet. In memory only and not networked: it is
    // dropped when the position commits, and a restart starts the search again. See keeper/creation § Placement.
    private final Map<UUID, PlacementSearch<BlockPos>> searches = new HashMap<>();

    // The sizes of pad each of those searches goes by, kept and dropped the same way.
    private final Map<UUID, PadSizes> padSizes = new HashMap<>();

    // The centers of the old pads each of those searches has found built over, kept and dropped the same way.
    private final Map<UUID, Set<BlockPos>> ruledOutPads = new HashMap<>();

    // The ground survey each Keeper record has open: of the spot its search is reading, or, once it has a position, of its
    // pad's land. In memory only and not networked. Every one here holds land loaded, or will, until it is released.
    private final Map<UUID, GroundSurvey> surveys = new HashMap<>();

    // The pings of a Keeper's fall not yet played. Neither saved nor networked: a ping still waiting when the level
    // unloads or the world stops is lost, and nothing owes it. See keeper/defeat § The fall.
    private final ChimeQueue chimes = new ChimeQueue();

    // The mismatch reportMismatch() last logged, so that it logs a change and not every tick of the same mismatch.
    private Set<Integer> lastReportedMismatch = Set.of();

    public KeeperFixture() {
        registerCustom(KEY_KEEPERS, this::saveRecords, this::loadRecords);
        registerCustom(KEY_PENDING_ATTACH, this::savePendingAttach, this::loadPendingAttach);
        registerCustom(KEY_PADS, this::savePads, this::loadPads);
    }

    private void saveRecords(CompoundTag root) {
        Satchel.requireServer();

        ListTag list = new ListTag();
        for (KeeperRecord record : records) {
            list.add(saveKeeper(record));
        }
        root.put(KEY_KEEPERS, list);
    }

    private void loadRecords(CompoundTag root) {
        records.clear();
        if (!root.contains(KEY_KEEPERS, Tag.TAG_LIST)) {
            return;
        }

        ListTag list = root.getList(KEY_KEEPERS, Tag.TAG_COMPOUND);
        for (Tag t : list) {
            records.add(loadKeeper((CompoundTag) t));
        }
    }

    private static CompoundTag saveKeeper(KeeperRecord r) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("bossId", r.bossId());
        tag.putInt("layer", r.layer());
        tag.putBoolean("hasPathPosition", r.pathPosition().isPresent());
        r.pathPosition().ifPresent(p -> tag.putInt("pathPosition", p));
        tag.putString("body", r.body());
        tag.putBoolean("hasBorderId", r.borderId().isPresent());
        r.borderId().ifPresent(id -> tag.putUUID("borderId", id));
        tag.putBoolean("hasAnchor", r.anchor() != null);
        if (r.anchor() != null) {
            tag.putInt("anchorX", r.anchor().getX());
            tag.putInt("anchorY", r.anchor().getY());
            tag.putInt("anchorZ", r.anchor().getZ());
        }
        tag.putBoolean("hasPlatform", r.platformPos() != null);
        if (r.platformPos() != null) {
            tag.putInt("platformX", r.platformPos().getX());
            tag.putInt("platformY", r.platformPos().getY());
            tag.putInt("platformZ", r.platformPos().getZ());
        }
        return tag;
    }

    private static KeeperRecord loadKeeper(CompoundTag tag) {
        return new KeeperRecord(
                tag.getUUID("bossId"),
                tag.getInt("layer"),
                tag.getBoolean("hasPathPosition") ? OptionalInt.of(tag.getInt("pathPosition")) : OptionalInt.empty(),
                tag.getString("body"),
                tag.getBoolean("hasBorderId") ? Optional.of(tag.getUUID("borderId")) : Optional.empty(),
                tag.getBoolean("hasAnchor")
                        ? new BlockPos(tag.getInt("anchorX"), tag.getInt("anchorY"), tag.getInt("anchorZ"))
                        : null,
                tag.getBoolean("hasPlatform")
                        ? new BlockPos(tag.getInt("platformX"), tag.getInt("platformY"), tag.getInt("platformZ"))
                        : null
        );
    }

    // A list of UUIDs, each as NbtUtils writes one.
    private void savePendingAttach(CompoundTag root) {
        Satchel.requireServer();

        ListTag list = new ListTag();
        for (UUID id : pendingAttach) {
            list.add(NbtUtils.createUUID(id));
        }
        root.put(KEY_PENDING_ATTACH, list);
    }

    private void loadPendingAttach(CompoundTag root) {
        pendingAttach.clear();
        if (!root.contains(KEY_PENDING_ATTACH, Tag.TAG_LIST)) {
            return;
        }

        ListTag list = root.getList(KEY_PENDING_ATTACH, Tag.TAG_INT_ARRAY);
        for (Tag t : list) {
            pendingAttach.add(NbtUtils.loadUUID(t));
        }
    }

    private void savePads(CompoundTag root) {
        Satchel.requireServer();

        ListTag list = new ListTag();
        for (PadRecord pad : pads.values()) {
            CompoundTag tag = new CompoundTag();
            tag.putLong("center", pad.center().asLong());
            tag.putLong("min", pad.min().asLong());
            tag.putLong("max", pad.max().asLong());
            tag.putInt("core", pad.core());
            tag.putInt("width", pad.width());
            tag.putBoolean("lit", pad.lit());
            list.add(tag);
        }
        root.put(KEY_PADS, list);
    }

    private void loadPads(CompoundTag root) {
        pads.clear();
        if (!root.contains(KEY_PADS, Tag.TAG_LIST)) {
            return;
        }

        for (Tag t : root.getList(KEY_PADS, Tag.TAG_COMPOUND)) {
            CompoundTag tag = (CompoundTag) t;
            PadRecord pad = new PadRecord(BlockPos.of(tag.getLong("center")), BlockPos.of(tag.getLong("min")),
                    BlockPos.of(tag.getLong("max")), tag.getInt("core"), tag.getInt("width"), tag.getBoolean("lit"));
            pads.put(pad.center(), pad);
        }
    }

    @Override
    public void onLoaded() {
        super.onLoaded();
        OUT.info("[Keeper] onLoaded(): Keepers loaded: " + records.size());
    }

    // ------------------------------------------------------------------
    // Queries
    // ------------------------------------------------------------------

    /** A snapshot of every Keeper record: a defensive copy, so a caller may iterate while creating more. */
    public List<KeeperRecord> all() {
        return List.copyOf(records);
    }

    public Optional<KeeperRecord> get(UUID bossId) {
        return records.stream()
                .filter(r -> r.bossId().equals(bossId))
                .findFirst();
    }

    /**
     * Every {@code layer} that has a Keeper record. The path reconciliation compares it with the layers of the
     * Borders on the path.
     */
    public Set<Integer> layers() {
        return records.stream()
                .map(KeeperRecord::layer)
                .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Whether any Keeper of {@code borderId} is still alive, by the base records in {@code bosses}: the path
     * grows only when the last one falls. A Keeper that has just been defeated does not count, since its
     * record is marked before its kind is asked what the defeat does.
     */
    // see wiki frontiermode/architecture/keeper/defeat § Cascade gating: on-path, and last one standing
    public boolean anyAliveWithBorderId(BossFixture bosses, UUID borderId) {
        Objects.requireNonNull(borderId, "borderId");
        return records.stream()
                .filter(r -> r.borderId().map(borderId::equals).orElse(false))
                .anyMatch(r -> bosses.get(r.bossId()).map(BossRecord::alive).orElse(false));
    }

    /**
     * The first Keeper record whose {@code borderId} is {@code borderId}, alive or defeated, materialized or not: what
     * a Border change request asks. More than one record can share a Border (the cascade gating exists for that) and
     * any one of them holds it, so which one comes back does not matter. Unlike {@link #anyAliveWithBorderId} it reads
     * no base record and counts a defeated one.
     */
    // see wiki frontiermode/architecture/keeper/creation § A Keeper holds its Border still
    public Optional<KeeperRecord> firstForBorder(UUID borderId) {
        Objects.requireNonNull(borderId, "borderId");
        return records.stream()
                .filter(r -> r.borderId().map(borderId::equals).orElse(false))
                .findFirst();
    }

    /** A snapshot of every pad built, a Keeper's or not. */
    public List<PadRecord> pads() {
        return List.copyOf(pads.values());
    }

    /** The pad whose box holds {@code pos}. */
    public Optional<PadRecord> padAt(BlockPos pos) {
        return pads.values().stream().filter(pad -> pad.holds(pos)).findFirst();
    }

    /** The pad centered at {@code center}. */
    public Optional<PadRecord> pad(BlockPos center) {
        return Optional.ofNullable(pads.get(center));
    }

    /** Records a pad just built, in place of any at the same center. */
    public void addPad(PadRecord pad) {
        Satchel.requireServer();
        Objects.requireNonNull(pad, "pad");

        pads.put(pad.center(), pad);
        changed();
    }

    /** Records whether the veins of the pad at {@code center} are lit. */
    public void setPadLit(BlockPos center, boolean lit) {
        Satchel.requireServer();

        PadRecord pad = pads.get(center);
        if (pad != null && pad.lit() != lit) {
            pads.put(center, pad.withLit(lit));
            changed();
        }
    }

    /** A snapshot of the ids of the Borders waiting for {@code /boss attach}. */
    public Set<UUID> pendingAttach() {
        return Set.copyOf(pendingAttach);
    }

    // ------------------------------------------------------------------
    // Mutations
    // ------------------------------------------------------------------

    /**
     * Marks the fixture dirty and pushes it to clients now, so a Keeper's record reaches a client with its
     * base record instead of up to the sync interval later.
     */
    private void changed() {
        markDirty();
        getBundle().forceSync();
    }

    /** Adds a record. The Keeper kind's {@code onCreate} is the one caller. */
    public void add(KeeperRecord record) {
        Satchel.requireServer();
        Objects.requireNonNull(record, "record");

        records.add(record);
        changed();
    }

    /** The search for a place of the record for {@code bossId}, from {@code start} if it has none yet. Server only. */
    public PlacementSearch<BlockPos> searchFor(UUID bossId, Supplier<PlacementSearch<BlockPos>> start) {
        Satchel.requireServer();
        Objects.requireNonNull(bossId, "bossId");

        return searches.computeIfAbsent(bossId, id -> start.get());
    }

    /**
     * The sizes of pad the search of {@code bossId} goes by, from {@code read} if it has none yet. They stay as they are
     * when the search starts over. Server only.
     */
    public PadSizes padSizesFor(UUID bossId, Supplier<PadSizes> read) {
        Satchel.requireServer();
        Objects.requireNonNull(bossId, "bossId");

        return padSizes.computeIfAbsent(bossId, id -> read.get());
    }

    /** The centers of the pads the search of {@code bossId} has ruled out. */
    public Set<BlockPos> ruledOutPads(UUID bossId) {
        return Set.copyOf(ruledOutPads.getOrDefault(bossId, Set.of()));
    }

    /**
     * Rules out the pad centered at {@code center} for {@code bossId}, whose search starts over with nothing counted,
     * since the spots near that pad are crowded from now on.
     */
    public void ruleOutPad(UUID bossId, BlockPos center) {
        Satchel.requireServer();

        ruledOutPads.computeIfAbsent(bossId, id -> new HashSet<>()).add(center);
        searches.remove(bossId);
    }

    /** Drops the search of {@code bossId}, with its pad sizes and the pads it ruled out, and releases its survey. */
    public void endSearch(UUID bossId) {
        releaseSurvey(bossId);
        searches.remove(bossId);
        padSizes.remove(bossId);
        ruledOutPads.remove(bossId);
    }

    /** The ground survey {@code bossId} has open. */
    public Optional<GroundSurvey> survey(UUID bossId) {
        return Optional.ofNullable(surveys.get(bossId));
    }

    /**
     * Keeps {@code survey} as the one {@code bossId} has open, until {@link #releaseSurvey}, and returns it.
     *
     * @throws IllegalStateException if it has one open already, whose land nobody would let go
     */
    public GroundSurvey keepSurvey(UUID bossId, GroundSurvey survey) {
        Satchel.requireServer();

        if (surveys.putIfAbsent(bossId, survey) != null) {
            throw new IllegalStateException("[Keeper] keepSurvey(): bossId=" + bossId + " has a survey open already.");
        }
        return survey;
    }

    /** Releases the ground survey {@code bossId} has open, and does nothing if it has none. */
    public void releaseSurvey(UUID bossId) {
        Satchel.requireServer();

        GroundSurvey survey = surveys.remove(bossId);
        if (survey != null) {
            survey.release();
        }
    }

    /** Queues a ping of a Keeper's fall at ({@code x}, {@code y}, {@code z}), due at level game time {@code dueTick}. */
    public void queueChime(double x, double y, double z, long dueTick) {
        Satchel.requireServer();

        chimes.queue(x, y, z, dueTick);
    }

    /** Takes the pings due at level game time {@code gameTime} or earlier, in the order they were queued. */
    public List<ChimeQueue.Ping> takeDue(long gameTime) {
        Satchel.requireServer();

        return chimes.takeDue(gameTime);
    }

    /** Drops the record for {@code bossId}, its search and its survey; returns the record, or empty if there was none. */
    public Optional<KeeperRecord> remove(UUID bossId) {
        Satchel.requireServer();

        endSearch(bossId);
        Optional<KeeperRecord> existing = get(bossId);
        if (existing.isPresent()) {
            records.remove(existing.get());
            changed();
        }
        return existing;
    }

    /**
     * Records the point the path grows from when the Keeper falls, in the tick its position commits. Once per record: a
     * second call for a record that already has one is a logged no-op. {@link RecordChange#NO_RECORD} for a missing
     * record, {@code WRONG_STATE} for one that already has an anchor.
     */
    public RecordChange setAnchor(UUID bossId, BlockPos anchor) {
        Satchel.requireServer();
        Objects.requireNonNull(anchor, "anchor");

        Optional<KeeperRecord> existing = get(bossId);
        if (existing.isEmpty()) {
            OUT.warn("[Keeper] setAnchor(): no record for bossId=" + Ids.shortId(bossId) + " -- ignoring.");
            return RecordChange.NO_RECORD;
        }
        if (existing.get().anchor() != null) {
            OUT.warn("[Keeper] setAnchor(): bossId=" + Ids.shortId(bossId) + " already has an anchor -- ignoring.");
            return RecordChange.WRONG_STATE;
        }

        records.remove(existing.get());
        records.add(existing.get().withAnchor(anchor));
        markDirty();
        return RecordChange.DONE;
    }

    /**
     * Records that the Keeper's pad is in place, by its center. Once per record: a second call for a record
     * that already has one is a logged no-op, so a respawned Keeper returns onto the pad already there and it
     * is never built again. {@link RecordChange#NO_RECORD} for a missing record, {@code WRONG_STATE} for one
     * that already has a platform.
     */
    public RecordChange setPlatform(UUID bossId, BlockPos platformPos) {
        Satchel.requireServer();
        Objects.requireNonNull(platformPos, "platformPos");

        Optional<KeeperRecord> existing = get(bossId);
        if (existing.isEmpty()) {
            OUT.warn("[Keeper] setPlatform(): no record for bossId=" + Ids.shortId(bossId) + " -- ignoring.");
            return RecordChange.NO_RECORD;
        }
        if (existing.get().platformBuilt()) {
            OUT.warn("[Keeper] setPlatform(): bossId=" + Ids.shortId(bossId) + " already has a platform -- ignoring.");
            return RecordChange.WRONG_STATE;
        }

        records.remove(existing.get());
        records.add(existing.get().withPlatform(platformPos));
        markDirty();
        return RecordChange.DONE;
    }

    /**
     * Marks {@code borderId} as waiting for {@code /boss attach}. The Keeper kind's {@code onRemoved} calls it
     * when the removed Keeper's Border is on the path.
     *
     * @return {@link SetChange#CHANGED} if {@code borderId} was added; {@link SetChange#UNCHANGED} if it was
     *         already pending, which is not an error
     */
    public SetChange addPendingAttach(UUID borderId) {
        Satchel.requireServer();
        Objects.requireNonNull(borderId, "borderId");

        if (!pendingAttach.add(borderId)) {
            return SetChange.UNCHANGED;
        }
        markDirty();
        return SetChange.CHANGED;
    }

    /**
     * Clears {@code borderId} from the pending set. {@code /boss attach} calls it once it has created a Keeper for
     * that Border.
     *
     * @return {@link SetChange#CHANGED} if {@code borderId} was removed; {@link SetChange#UNCHANGED} if it was not
     *         pending, which is not an error
     */
    public SetChange removePendingAttach(UUID borderId) {
        Satchel.requireServer();
        Objects.requireNonNull(borderId, "borderId");

        if (!pendingAttach.remove(borderId)) {
            return SetChange.UNCHANGED;
        }
        markDirty();
        return SetChange.CHANGED;
    }

    // ------------------------------------------------------------------
    // Path reconciliation
    // ------------------------------------------------------------------

    /**
     * Compares the path's layers with the Keeper records' layers and logs a path layer with no Keeper, once when
     * it appears and once when it is gone.
     *
     * <p>A gap whose border id is in {@link #pendingAttach()} logs at {@code OUT.info}, since
     * {@code /boss delete} of an on-path Keeper leaves one, and any other gap at {@code OUT.warn}, since it is a
     * data bug.
     *
     * @param pathLayers each layer on the path, and the id of its Border
     */
    public void reportMismatch(Level level, Map<Integer, UUID> pathLayers) {
        Set<Integer> missing = new HashSet<>(pathLayers.keySet());
        missing.removeAll(layers());

        if (missing.equals(lastReportedMismatch)) {
            return;
        }

        if (missing.isEmpty()) {
            OUT.info("[Keeper] reportMismatch(): previously-mismatched layer(s) " + lastReportedMismatch
                    + " no longer mismatched in level " + level.dimension().location() + ".");
            lastReportedMismatch = Set.of();
            return;
        }

        Set<UUID> pending = pendingAttach();
        Set<Integer> awaitingAttach = new HashSet<>();
        Set<Integer> uncovered = new HashSet<>();
        for (Integer layer : missing) {
            UUID borderId = pathLayers.get(layer);
            if (borderId != null && pending.contains(borderId)) {
                awaitingAttach.add(layer);
            } else {
                uncovered.add(layer);
            }
        }

        if (!awaitingAttach.isEmpty()) {
            OUT.info("[Keeper] reportMismatch(): path layer(s) " + awaitingAttach + " have no Keeper record in"
                    + " level " + level.dimension().location() + " -- awaiting /boss attach (pendingAttach),"
                    + " not a data bug.");
        }
        if (!uncovered.isEmpty()) {
            OUT.warn("[Keeper] reportMismatch(): path has border(s) at layer(s) " + uncovered
                    + " with no matching KeeperFixture record in level " + level.dimension().location()
                    + " -- real data bug (missed call site, crash between paired calls, or manual world"
                    + " editing), not a normal transient state.");
        }
        lastReportedMismatch = Set.copyOf(missing);
    }
}
