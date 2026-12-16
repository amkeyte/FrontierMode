package com.arryn.satchel.common.land;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;

/** How fast land has been built over the last minute, and how long a request needs at that rate. */
public final class LandPace {

    private static final long WINDOW_NANOS = Duration.ofMinutes(1).toNanos();

    private record Tick(long nanos, int built) {}

    private final Deque<Tick> ticks = new ArrayDeque<>();
    private int built;

    /** One tick on which a request was being built, and how many chunks it finished. */
    public void tick(long nanos, int chunksBuilt) {
        ticks.add(new Tick(nanos, chunksBuilt));
        built += chunksBuilt;
        while (nanos - ticks.element().nanos > WINDOW_NANOS) built -= ticks.remove().built;
    }

    /** Nothing is being built, so the time that passes says nothing about the rate. */
    public void clear() {
        ticks.clear();
        built = 0;
    }

    /**
     * How long request {@code mine} needs: the smallest of twice the chunks in it and every smaller one, twice the
     * chunks in it and every older one, and all the chunks there are, over the rate. A turn of each kind is half of
     * them, which is what the doubling is for.
     *
     * @param leftOldestFirst how many chunks each request being built has left, by when it was made
     * @return empty when no chunk was finished in the last minute
     */
    public Optional<Duration> estimate(int[] leftOldestFirst, int mine) {
        if (ticks.isEmpty()) return Optional.empty();
        // The oldest tick is where the time starts, so what it finished came before.
        int inThatTime = built - ticks.getFirst().built;
        if (inThatTime == 0) return Optional.empty();

        long smaller = leftOldestFirst[mine];
        long older = leftOldestFirst[mine];
        long all = 0;
        for (int i = 0; i < leftOldestFirst.length; i++) {
            int left = leftOldestFirst[i];
            all += left;
            if (i < mine) older += left;
            if (left < leftOldestFirst[mine] || left == leftOldestFirst[mine] && i < mine) smaller += left;
        }
        long chunks = Math.min(all, 2 * Math.min(smaller, older));
        long nanos = ticks.getLast().nanos - ticks.getFirst().nanos;
        return Optional.of(Duration.ofNanos(Math.round((double) chunks * nanos / inThatTime)));
    }
}
