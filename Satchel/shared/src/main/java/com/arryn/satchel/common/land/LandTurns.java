package com.arryn.satchel.common.land;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * Whose turn it is to have a chunk ordered: the request with the fewest chunks left, then the oldest, and so on in
 * turn. A small request is finished in moments and a large one is never shut out.
 */
public final class LandTurns {

    private boolean oldestNext;

    /**
     * Who gets this turn. Asking does not use it up; {@link #taken} does.
     *
     * @param oldestFirst every request, by when it was made
     * @param left        how many of its chunks are not built, those on order included
     * @param waiting     whether it has a chunk to order; one that has none is passed over
     * @return the request, or empty if none is waiting
     */
    public <T> Optional<T> next(List<T> oldestFirst, ToIntFunction<? super T> left, Predicate<? super T> waiting) {
        T next = null;
        for (T each : oldestFirst) {
            if (!waiting.test(each)) continue;
            if (oldestNext) return Optional.of(each);
            if (next == null || left.applyAsInt(each) < left.applyAsInt(next)) next = each;
        }
        return Optional.ofNullable(next);
    }

    /** An order was placed for the one {@link #next} named. */
    public void taken() {
        oldestNext = !oldestNext;
    }
}
