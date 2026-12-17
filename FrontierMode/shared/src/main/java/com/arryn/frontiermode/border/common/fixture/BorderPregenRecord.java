package com.arryn.frontiermode.border.common.fixture;

import java.util.Objects;
import java.util.UUID;

/**
 * Immutable per-border pregeneration record -- {@link BorderPregenFixture}'s sole persisted state, per
 * wiki/frontiermode/architecture/border-pregeneration.md's "Persisted state is one fact" section: whether a Border's
 * land is finished. Nothing else is saved. A Land Builder request lives only as long as the server run, so a Border
 * found unfinished after a restart asks again and Satchel finds what the earlier run built.
 *
 * <p>No record for a given {@code borderId} at all means "pregeneration was never triggered for this border" -- a third
 * state, distinct from "triggered, still in progress" ({@code complete=false}) and "complete" ({@code complete=true}).
 * See that page's "Starting a border's pregeneration is an explicit call" section.
 */
public final class BorderPregenRecord {

    private final UUID borderId;
    private final boolean complete;

    public BorderPregenRecord(UUID borderId, boolean complete) {
        this.borderId = Objects.requireNonNull(borderId, "borderId");
        this.complete = complete;
    }

    public UUID borderId() {
        return borderId;
    }

    public boolean complete() {
        return complete;
    }

    /** This record marked finished. Once {@code complete} is true it is never revisited. */
    public BorderPregenRecord completed() {
        return new BorderPregenRecord(borderId, true);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof BorderPregenRecord other)) return false;
        return borderId.equals(other.borderId);
    }

    @Override
    public int hashCode() {
        return borderId.hashCode();
    }
}
