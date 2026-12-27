package com.arryn.satchel.common.lifecycle;

import com.arryn.satchel.common.jig.guts.LogicalSide;

import java.util.Objects;

/**
 * Base scopeType for Satchel foundation scopeLifecycle events.
 *
 * These describe the operational state of Satchel on a logical side,
 * independent of any scopes.
 */
public abstract sealed class SatchelEvent
        permits SatchelEvent.Started,
        SatchelEvent.Stopped {

    private final LogicalSide side;

    /** An event about {@code side}'s Satchel. */
    protected SatchelEvent(LogicalSide side) {
        this.side = Objects.requireNonNull(side, "side");
    }

    /** The side it happened on. */
    public final LogicalSide side() {
        return side;
    }

    /* =============================================================
     * Events
     * ========================================================== */

    /**
     * Emitted exactly once when Satchel becomes operational
     * on this logical side.
     */
    public static final class Started extends SatchelEvent {
        /** Posted by Satchel only. */
        public Started(LogicalSide side) {
            super(side);
        }
    }

    /**
     * Satchel shut down on this logical side. Nothing posts it: a foundation stays up from one world to the next
     * and is never stopped.
     */
    public static final class Stopped extends SatchelEvent {
        /** Says {@code side} has stopped. */
        public Stopped(LogicalSide side) {
            super(side);
        }
    }
}
