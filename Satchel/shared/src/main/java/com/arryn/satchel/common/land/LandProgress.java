package com.arryn.satchel.common.land;

import java.util.Objects;

/**
 * Says that {@code request} moved on: posted on the server's bus when its state changes, and every 100 ticks while it
 * is checked or built. A module compares {@link LandRequest#id()} to find its own. The event is a nudge and the request
 * is the truth, so a module that misses one loses nothing.
 */
public record LandProgress(LandRequest request) {

    /** Refuses a null request. */
    public LandProgress {
        Objects.requireNonNull(request, "request");
    }
}
