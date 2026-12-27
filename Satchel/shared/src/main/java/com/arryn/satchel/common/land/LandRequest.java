package com.arryn.satchel.common.land;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/**
 * A module's handle on the land it asked for with {@code Satchel.requestLand}. It lives as long as the server run and
 * is never saved: a module saves only that its land is finished, and asks again after a restart for whatever was not.
 * Server thread only.
 */
public interface LandRequest {

    /** Where a request is. */
    enum State {
        /** Finding out which of its chunks are built already. Nothing is ordered for it yet. */
        CHECKING,
        /** Taking its turns at being built. */
        BUILDING,
        /** Out of the turns until {@link #resume}. */
        PAUSED,
        /** Every one of its chunks is built. */
        DONE,
        /** Ended by {@link #cancel}, or because its dimension unloaded or the server stopped. */
        CANCELLED;

        /** Whether a request in this state never changes again. */
        public boolean isOver() {
            return this == DONE || this == CANCELLED;
        }
    }

    /** Identifies this request. */
    UUID id();

    /** Where it is now. */
    State state();

    /** The chunks in the list, one that appeared twice counted once. */
    int total();

    /** How many of them are known to be built. */
    int done();

    /**
     * How long it needs at the rate of the last minute, with its place in the turns. Empty unless it is
     * {@link State#BUILDING}, and while no chunk was finished in that minute. It is no promise.
     */
    Optional<Duration> estimate();

    /**
     * Takes it out of the turns. Its chunks already on order are finished.
     *
     * @return the state it is in now; a request that is over is left as it is
     */
    State pause();

    /**
     * Puts a paused request back where it was.
     *
     * @return the state it is in now; a request that is over is left as it is
     */
    State resume();

    /**
     * Ends it. Built land stays built.
     *
     * @return the state it is in now; a request that is over is left as it is
     */
    State cancel();
}
