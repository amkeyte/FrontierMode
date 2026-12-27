package com.arryn.satchel.common.land;

import com.arryn.satchel.common.util.out.OUT;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.minecraft.world.level.ChunkPos;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Every request there is and the work on them, one {@link #tick} at a time. It reaches the game only through each
 * dimension's {@link LandGround}, so it can be tried without one. Server thread only.
 */
public final class LandWork {

    /** Chunks looked into in a tick, over all requests: once for the check, and once for placing orders. */
    private static final int LOOKS_PER_TICK = 1024;

    private static final int POST_EVERY_TICKS = 100;
    private static final int REPORT_EVERY_TICKS = 100;

    /** An order out for this many ticks is for a chunk that will never come. */
    private static final int LOST_AFTER_TICKS = 2400;

    private final Consumer<LandProgress> post;
    private final Map<LandGround, LandDimension> dimensions = new HashMap<>();

    /** By when they were made. One that is over stays until that has been posted. */
    private final List<LandJob> jobs = new ArrayList<>();

    private final LandClutch clutch = new LandClutch();
    private final LandTurns turns = new LandTurns();
    private final LandPace pace = new LandPace();

    // Since the last debug line.
    private int ticks;
    private int lateTicks;
    private int built;
    private int found;
    private long lowestHeadroom;
    private long sinceNanos;

    /**
     * Work with no requests yet.
     *
     * @param post hears every {@link LandProgress}, from inside {@link #tick} and nowhere else
     */
    public LandWork(Consumer<LandProgress> post) {
        this.post = post;
    }

    /**
     * Takes on a request for {@code chunks} on {@code ground}. The work itself is done by {@link #tick}.
     *
     * @param checks whether to find out first which of the chunks are built already
     */
    public LandRequest request(LandGround ground, List<ChunkPos> chunks, boolean checks) {
        LandJob job = new LandJob(this, dimensions.computeIfAbsent(ground, LandDimension::new), chunks, checks);
        jobs.add(job);
        return job;
    }

    /**
     * One server tick.
     *
     * @param nanos          the time now, on any clock that only goes forward
     * @param headroomMillis the milliseconds until the next tick is due, below zero when the server is behind
     * @param maximum        the most chunks that may be on order; 0 places no new order
     */
    public void tick(long nanos, long headroomMillis, int maximum) {
        int onOrder = onOrder();
        if (jobs.isEmpty() && onOrder == 0) return;

        boolean building = onOrder > 0 || any(LandRequest.State.BUILDING);
        boolean working = building || any(LandRequest.State.CHECKING);

        int allowed = clutch.allow(headroomMillis, maximum, onOrder);
        int collected = collect(headroomMillis >= -LandRules.HOLD_BEHIND_MILLIS);
        check();
        order(allowed);

        if (building) pace.tick(nanos, collected);
        else pace.clear();

        if (working) report(nanos, headroomMillis, maximum, collected);
        postProgress();
    }

    /** Takes every finished chunk off order and lets it go. */
    private int collect(boolean timed) {
        int collected = 0;
        for (LandDimension dimension : dimensions.values()) {
            ObjectIterator<Long2IntMap.Entry> orders = dimension.orders.long2IntEntrySet().iterator();
            while (orders.hasNext()) {
                Long2IntMap.Entry order = orders.next();
                long chunk = order.getLongKey();
                if (dimension.ground.isLoaded(chunk)) {
                    orders.remove();
                    dimension.ground.release(chunk);
                    dimension.notes.add(chunk);
                    for (LandJob job : jobs) {
                        if (job.dimension == dimension) job.built(chunk);
                    }
                    collected++;
                } else if (timed) {
                    int out = order.getIntValue() + 1;
                    if (out == LOST_AFTER_TICKS) throw lost(dimension, chunk);
                    order.setValue(out);
                }
            }
        }
        return collected;
    }

    private IllegalStateException lost(LandDimension dimension, long chunk) {
        List<String> wantedBy = jobs.stream()
                .filter(job -> job.dimension == dimension && job.needs(chunk))
                .map(job -> job.id().toString())
                .toList();
        return new IllegalStateException("The game never built chunk " + new ChunkPos(chunk) + " in "
                + dimension.ground.name() + ", on order for " + LOST_AFTER_TICKS + " ticks for land request(s) "
                + wantedBy);
    }

    /** Takes in what the save files answered, then looks into more chunks, for the request nearest to done first. */
    private void check() {
        for (LandDimension dimension : dimensions.values()) {
            for (LandReads.Answer answer; (answer = dimension.reads.poll()) != null; ) {
                if (answer.built()) {
                    dimension.notes.add(answer.chunk());
                    found++;
                }
                answer.job().answered(answer.chunk(), answer.built());
            }
        }

        int looks = LOOKS_PER_TICK;
        for (LandJob job; looks > 0 && (job = nextToCheck()) != null; ) {
            while (looks > 0 && canCheck(job)) {
                long chunk = job.toCheck.dequeueLong();
                looks--;
                if (!job.needs(chunk)) continue;
                if (job.dimension.isKnown(chunk)) {
                    foundBuilt(job, chunk);
                } else {
                    job.askSaved(chunk);
                }
            }
        }
    }

    /** The chunk turned out to be there already. */
    private void foundBuilt(LandJob job, long chunk) {
        job.dimension.notes.add(chunk);
        job.built(chunk);
        found++;
    }

    private LandJob nextToCheck() {
        LandJob next = null;
        for (LandJob job : jobs) {
            if (canCheck(job) && (next == null || job.toCheck.size() < next.toCheck.size())) next = job;
        }
        return next;
    }

    private static boolean canCheck(LandJob job) {
        return !job.toCheck.isEmpty() && job.state() == LandRequest.State.CHECKING && job.dimension.reads.hasRoom();
    }

    /** Orders chunks turn by turn until {@code allowed} are out, passing over any that came to be built. */
    private void order(int allowed) {
        int onOrder = onOrder();
        for (int looks = 0; looks < LOOKS_PER_TICK && onOrder < allowed; looks++) {
            Optional<LandJob> next = turns.next(jobs, LandJob::left, LandWork::canOrder);
            if (next.isEmpty()) return;

            LandJob job = next.get();
            long chunk = job.toOrder.dequeueLong();
            LandDimension dimension = job.dimension;
            // One on order for another request counts for this one too when it is collected.
            if (!job.needs(chunk) || dimension.orders.containsKey(chunk)) continue;
            if (job.checks ? dimension.isKnown(chunk) : dimension.ground.isLoaded(chunk)) {
                foundBuilt(job, chunk);
                continue;
            }
            dimension.order(chunk);
            onOrder++;
            turns.taken();
        }
    }

    private static boolean canOrder(LandJob job) {
        return !job.toOrder.isEmpty() && job.state() == LandRequest.State.BUILDING;
    }

    /** A handler may ask for land, or pause or cancel any request, so this goes round a copy. */
    private void postProgress() {
        for (LandJob job : List.copyOf(jobs)) {
            LandRequest.State state = job.state();
            job.ticksSincePosted++;
            boolean moving = state == LandRequest.State.CHECKING || state == LandRequest.State.BUILDING;
            if (state == job.posted && !(moving && job.ticksSincePosted >= POST_EVERY_TICKS)) continue;

            job.posted = state;
            job.ticksSincePosted = 0;
            if (state.isOver()) jobs.remove(job);
            post.accept(new LandProgress(job));
        }
    }

    /** Lets go of the chunks on order that no request needs any more. */
    void releaseUnneeded(LandDimension dimension) {
        for (LongIterator orders = dimension.orders.keySet().iterator(); orders.hasNext(); ) {
            long chunk = orders.nextLong();
            if (jobs.stream().anyMatch(job -> job.dimension == dimension && job.needs(chunk))) continue;

            orders.remove();
            dimension.ground.release(chunk);
        }
    }

    Optional<Duration> estimate(LandJob job) {
        if (job.state() != LandRequest.State.BUILDING) return Optional.empty();
        List<LandJob> building = jobs.stream().filter(each -> each.state() == LandRequest.State.BUILDING).toList();
        return pace.estimate(building.stream().mapToInt(LandJob::left).toArray(), building.indexOf(job));
    }

    /** The dimension is unloading: ends its requests and releases its chunks. */
    public void close(LandGround ground) {
        LandDimension dimension = dimensions.remove(ground);
        if (dimension == null) return;

        jobs.stream().filter(job -> job.dimension == dimension).forEach(LandJob::end);
        dimension.releaseAll();
        dimension.reads.close();
    }

    /** The server is stopping: ends every request, with nothing posted, and releases every chunk. */
    public void reset() {
        List.copyOf(dimensions.keySet()).forEach(this::close);
        jobs.clear();
        clutch.reset();
        pace.clear();
        ticks = 0;
        found = 0;
    }

    /** Chunks asked of the game and not yet collected, over every dimension. */
    public int onOrder() {
        int onOrder = 0;
        for (LandDimension dimension : dimensions.values()) onOrder += dimension.orders.size();
        return onOrder;
    }

    private boolean any(LandRequest.State state) {
        for (LandJob job : jobs) {
            if (job.state() == state) return true;
        }
        return false;
    }

    /* =============================================================
     * The debug line
     * ========================================================== */

    private void report(long nanos, long headroomMillis, int maximum, int collected) {
        if (ticks == 0) {
            lateTicks = 0;
            built = 0;
            lowestHeadroom = Long.MAX_VALUE;
            sinceNanos = nanos;
        }
        ticks++;
        if (headroomMillis < 0) lateTicks++;
        lowestHeadroom = Math.min(lowestHeadroom, headroomMillis);
        built += collected;

        int open = 0;
        int left = 0;
        for (LandJob job : jobs) {
            if (job.state().isOver()) continue;
            open++;
            left += job.left();
        }
        if (ticks < REPORT_EVERY_TICKS && open > 0) return;

        OUT.debug(String.format(
                "[LandBuilder] report(): limit %d of %d, %d on order, %d request(s), %d chunks left -- last %d ticks, %.1f s: "
                        + "%d built, %d found built already, lowest headroom %d ms, %d late",
                clutch.limit(), maximum, onOrder(), open, left, ticks, (nanos - sinceNanos) / 1e9, built, found,
                lowestHeadroom, lateTicks));
        ticks = 0;
        found = 0;
    }
}
