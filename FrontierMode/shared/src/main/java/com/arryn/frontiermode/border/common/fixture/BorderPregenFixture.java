package com.arryn.frontiermode.border.common.fixture;

import com.arryn.frontiermode.FrontierKeys;
import com.arryn.frontiermode.border.common.BorderPregenLogic;
import com.arryn.frontiermode.border.common.bundle.BordersBundle;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.fixture.SatchelFixture;
import com.arryn.satchel.common.jig.level.LevelScope;
import com.arryn.satchel.common.land.LandRequest;
import com.arryn.satchel.common.util.Ids;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Fourth sibling fixture to {@link BordersFixture} inside
 * {@link com.arryn.frontiermode.border.common.bundle.BordersBundle} -- has a border's entire disk generated, once
 * explicitly triggered to, by asking Satchel's Land Builder for it, per
 * wiki/frontiermode/architecture/border-pregeneration.md. Registered alongside its siblings in
 * {@code BorderJig.build()}.
 *
 * <p>Border does not generate chunks: it hands the Land Builder the list ({@link BorderPregenLogic#chunksFor}), one
 * {@link LandRequest} for each unfinished Border, and reads the request's {@code state()} each tick. It sets no pace of
 * its own; the Land Builder shares the server's time among every request it has open.
 *
 * <p><b>Pregeneration is an explicit action, never automatic on border creation</b> -- see that page's "Starting a
 * border's pregeneration is an explicit call" section. No record for a given border id at all means "never
 * triggered," a real third state alongside "in progress" ({@link BorderPregenRecord#complete()} {@code == false}) and
 * "complete."
 *
 * <p>Tick-driven work runs through {@link #onJigTick()} -- fixture-level, automatically invoked once per valid tick for
 * this fixture's own bundle instance (Satchel's {@code TrackerFixture} is the precedent for this hook), so no separate
 * {@code EventHandlers} wiring is needed in {@code BorderJig.build()}.
 */
public final class BorderPregenFixture extends SatchelFixture {

    private static final String KEY_JOBS = "pregenJobs";

    /** What a request was asked with, so a tick can tell when the Border has since changed. In memory only. */
    private record Asked(LandRequest request, BlockPos center, int radius) {
    }

    private final List<BorderPregenRecord> jobs = new ArrayList<>();

    // The request of each unfinished Border, and the center and radius it was asked with. Never saved: a request lives
    // as long as the server run, and a Border found unfinished after a restart asks again.
    private final Map<UUID, Asked> asked = new HashMap<>();

    // Wall-clock start times for the "how long did this take" log line below -- deliberately not
    // persisted (just a log nicety, not state anything reads back): a job resumed after a server
    // restart just logs its completion without a duration instead of a wrong one.
    private final Map<UUID, Long> startedAtMillis = new HashMap<>();

    public BorderPregenFixture() {
        registerCustom(KEY_JOBS, this::saveJobs, this::loadJobs);
    }

    private void saveJobs(CompoundTag root) {
        Satchel.requireServer();

        ListTag list = new ListTag();
        for (BorderPregenRecord record : jobs) {
            list.add(saveJob(record));
        }
        root.put(KEY_JOBS, list);
    }

    private void loadJobs(CompoundTag root) {
        jobs.clear();
        if (!root.contains(KEY_JOBS, Tag.TAG_LIST)) {
            return;
        }

        ListTag list = root.getList(KEY_JOBS, Tag.TAG_COMPOUND);
        for (Tag t : list) {
            jobs.add(loadJob((CompoundTag) t));
        }
    }

    private static CompoundTag saveJob(BorderPregenRecord r) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("borderId", r.borderId());
        tag.putBoolean("complete", r.complete());
        return tag;
    }

    private static BorderPregenRecord loadJob(CompoundTag tag) {
        return new BorderPregenRecord(tag.getUUID("borderId"), tag.getBoolean("complete"));
    }

    // ------------------------------------------------------------------
    // Queries
    // ------------------------------------------------------------------

    private Optional<BorderPregenRecord> get(UUID borderId) {
        return jobs.stream().filter(r -> r.borderId().equals(borderId)).findFirst();
    }

    /**
     * Per-border readiness. Per this fixture's own class doc, {@code false} covers three
     * different real states at once -- "never triggered," "in progress," and "this fixture
     * itself isn't ready to answer yet" (check {@link #isReady()} first for that last one, the
     * base, no-argument, whole-fixture question every {@link SatchelFixture} answers the same
     * way) -- a caller doesn't need to and can't distinguish which from this method alone,
     * matching {@code BorderAPI.isPregenReady()}'s own contract.
     */
    public boolean isReadyFor(UUID borderId) {
        return get(borderId).map(BorderPregenRecord::complete).orElse(false);
    }

    // ------------------------------------------------------------------
    // Mutations
    // ------------------------------------------------------------------

    /**
     * Starts a border's pregeneration job. A no-op (answers {@link PregenStart#ALREADY_STARTED}) if a job already
     * exists for {@code borderId}, whether still in progress or already complete -- calling this
     * twice is safe, not an error, per this fixture's own class doc.
     */
    @SuppressWarnings("UnusedReturnValue")
    public PregenStart start(UUID borderId) {
        Satchel.requireServer();
        Objects.requireNonNull(borderId, "borderId");

        if (get(borderId).isPresent()) {
            return PregenStart.ALREADY_STARTED;
        }

        jobs.add(new BorderPregenRecord(borderId, false));
        startedAtMillis.put(borderId, System.currentTimeMillis());
        markDirty();
        OUT.info("[BorderPregen] Pregeneration started for border " + Ids.shortId(borderId) + ".");
        return PregenStart.STARTED;
    }

    private void finish(UUID borderId) {
        BorderPregenRecord record = get(borderId).orElseThrow();
        jobs.remove(record);
        jobs.add(record.completed());
        markDirty();
    }

    // ------------------------------------------------------------------
    // Tick-driven work
    // ------------------------------------------------------------------

    @Override
    public void onJigTick() {
        if (!isReady()) {
            return;
        }

        if (!Satchel.isServer()) {
            return;
        }

        Level level = ((LevelScope) scope()).level();

        // Defensive copy -- finish() mutates `jobs` in place per record, same "don't iterate the live backing list
        // while mutating it" discipline BossFixture.all() documents.
        for (BorderPregenRecord record : List.copyOf(jobs)) {
            if (!record.complete()) {
                tickJob(level, record);
            }
        }
    }

    /**
     * One unfinished Border's tick, the five rules of border-pregeneration.md's "Each tick", in the page's order. A
     * request is read with {@code state()} and not through {@code LandProgress}: the event is a nudge and the request is
     * the truth, so a tick that looks loses nothing.
     */
    private void tickJob(Level level, BorderPregenRecord record) {
        UUID id = record.borderId();

        // direct sibling access within this fixture's own BordersBundle, not the
        // BorderAPI.CRUD() facade -- the facade exists for external callers, not internal bundle
        // communication (see BordersBundle -- this fixture is a sibling of BordersFixture in the
        // same bundle instance, reached here via getBundle() rather than a fresh level lookup).
        Optional<Border> borderOpt = this.<BordersBundle>getBundle()
                .get(FrontierKeys.BORDERS)
                .flatMap(fixture -> fixture.CRUD.get(id));
        Asked current = asked.get(id);

        // The Border no longer exists: nothing resolves for the id, so cancel what was asked and finish the job.
        if (borderOpt.isEmpty()) {
            if (current != null) {
                current.request().cancel();
                asked.remove(id);
            }
            startedAtMillis.remove(id);
            finish(id);
            OUT.info("[BorderPregen] Border " + Ids.shortId(id) + " no longer exists, its pregeneration is dropped.");
            return;
        }
        Border border = borderOpt.get();

        if (current != null) {
            LandRequest.State state = current.request().state();

            // Satchel says DONE: every chunk of the list is built.
            if (state == LandRequest.State.DONE) {
                asked.remove(id);
                finish(id);
                Long startedAt = startedAtMillis.remove(id);
                String durationText = startedAt != null
                        ? String.format(" (took %.1fs)", (System.currentTimeMillis() - startedAt) / 1000.0)
                        : "";
                OUT.info("[BorderPregen] Pregeneration complete for border " + Ids.shortId(id) + durationText + ".");
                return;
            }

            // Only Satchel cancels one of ours (the server run stopping, or the dimension unloading), since this
            // fixture drops its own request when it cancels one. Drop it; the rule below asks again.
            if (state == LandRequest.State.CANCELLED) {
                asked.remove(id);
                current = null;
            }
        }

        // The center or radius differs from what the request was asked with: cancel it and ask again below.
        if (current != null
                && (!current.center().equals(border.center()) || current.radius() != border.radius())) {
            current.request().cancel();
            asked.remove(id);
            current = null;
        }

        // No request: a Border just triggered, one found unfinished after a restart, or one whose request was dropped
        // above. Work out the list and ask. Satchel leaves out what is already built.
        if (current == null) {
            ask(level, border);
        }
    }

    private void ask(Level level, Border border) {
        List<ChunkPos> chunks = new ArrayList<>();
        for (int[] chunk : BorderPregenLogic.chunksFor(border.center().getX(), border.center().getZ(), border.radius())) {
            chunks.add(new ChunkPos(chunk[0], chunk[1]));
        }

        LandRequest request = Satchel.requestLand(level, chunks);
        asked.put(border.id(), new Asked(request, border.center(), border.radius()));
        OUT.info("[BorderPregen] Border " + Ids.shortId(border.id()) + " disk is " + chunks.size()
                + " chunks (radius " + border.radius() + " blocks).");
    }
}
