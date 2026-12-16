package com.arryn.satchel.common.land;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.world.level.ChunkPos;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** A {@link LandRequest} and its bookkeeping. Its state is worked out from what is left to do, and never set. */
final class LandJob implements LandRequest {

    private final UUID id = UUID.randomUUID();
    private final LandWork work;
    final LandDimension dimension;

    /** Whether it asks if its land is built already. SatchelHealth's does not. */
    final boolean checks;

    private final int total;

    /** Its chunks not known to be built, those on order included. */
    private final LongOpenHashSet left;

    /** In list order: those not looked into yet, then those known to be missing and not ordered. */
    final LongArrayFIFOQueue toCheck = new LongArrayFIFOQueue();
    final LongArrayFIFOQueue toOrder = new LongArrayFIFOQueue();

    /** Chunks whose save-file read has not answered. */
    private int reading;

    private boolean paused;
    private boolean cancelled;

    /** The state last posted, and the ticks since anything was. */
    State posted = State.CHECKING;
    int ticksSincePosted;

    LandJob(LandWork work, LandDimension dimension, List<ChunkPos> chunks, boolean checks) {
        this.work = work;
        this.dimension = dimension;
        this.checks = checks;
        this.left = new LongOpenHashSet(chunks.size());
        LongArrayFIFOQueue first = checks ? toCheck : toOrder;
        for (ChunkPos pos : chunks) {
            if (left.add(pos.toLong())) first.enqueue(pos.toLong());
        }
        this.total = left.size();
    }

    boolean needs(long chunk) {
        return !cancelled && left.contains(chunk);
    }

    int left() {
        return left.size();
    }

    void built(long chunk) {
        left.remove(chunk);
    }

    void askSaved(long chunk) {
        reading++;
        dimension.reads.ask(this, chunk);
    }

    /** The save file's answer. A chunk that came to be built in the meantime is no longer needed. */
    void answered(long chunk, boolean built) {
        reading--;
        if (built) built(chunk);
        else if (needs(chunk)) toOrder.enqueue(chunk);
    }

    void end() {
        if (!state().isOver()) cancelled = true;
    }

    @Override
    public UUID id() {
        return id;
    }

    @Override
    public State state() {
        if (cancelled) return State.CANCELLED;
        if (left.isEmpty()) return State.DONE;
        if (paused) return State.PAUSED;
        return toCheck.isEmpty() && reading == 0 ? State.BUILDING : State.CHECKING;
    }

    @Override
    public int total() {
        return total;
    }

    @Override
    public int done() {
        return total - left.size();
    }

    @Override
    public Optional<Duration> estimate() {
        return work.estimate(this);
    }

    @Override
    public State pause() {
        paused = true;
        return state();
    }

    @Override
    public State resume() {
        paused = false;
        return state();
    }

    @Override
    public State cancel() {
        end();
        work.releaseUnneeded(dimension);
        return state();
    }
}
