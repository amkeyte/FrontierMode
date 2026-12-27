package com.arryn.frontiermode.border.common.fixture;

import com.arryn.frontiermode.border.common.BorderPlayerEval;
import com.arryn.frontiermode.border.common.BorderPlayerLogic;
import com.arryn.satchel.common.fixture.SatchelFixture;
import net.minecraft.core.BlockPos;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Holds a player's {@link BorderPlayerStatus} and is the only thing that computes one. Not persisted or synced: it is
 * recomputed from the level's Borders and the player's position each time {@link #accept} runs, every tick.
 */
public final class BorderPlayerStatusFixture extends SatchelFixture {

    private BorderPlayerStatus current;

    private final BorderPlayerLogic logic = new BorderPlayerLogic();

    // ---------------------------------------------------------------------
    // Acceptance (authoritative choke point)
    // ---------------------------------------------------------------------

    /**
     * Recomputes the player's status and keeps it if it has changed. The proposal carries identity only; every derived
     * value is worked out here.
     */
    public BorderPlayerStatus accept(
            BorderPlayerStatusProposal proposal,
            List<Border> borders,
            BlockPos pos
    ) {
        Objects.requireNonNull(proposal, "proposal");

        BorderPlayerStatus next =
                compute(proposal.playerId(), borders, pos);

        if (!Objects.equals(current, next)) {
            current = next;
            markDirty();
        }

        return current;
    }

    // ---------------------------------------------------------------------
    // Internal computation
    // ---------------------------------------------------------------------

    private BorderPlayerStatus compute(
            UUID playerId,
            List<Border> borders,
            BlockPos pos
    ) {
        // The previous snapshot goes in so that the sickness severity climbs on from where it was.
        BorderPlayerEval eval = logic.evaluate(borders, pos, current);

        return new BorderPlayerStatus(
                this,
                playerId,
                eval.nearestBorderId(),
                eval.distanceToNearest(),
                eval.insideNearest(),
                eval.relevantLayer(),
                eval.nearestLayer(),
                eval.frontierDistance(),
                eval.sicknessSeverity()
        );
    }

    // ---------------------------------------------------------------------
    // Read-only access
    // ---------------------------------------------------------------------

    /**
     * The status as of the last {@link #accept}; null before the first and just after {@link #resetSicknessSeverity()}.
     */
    public BorderPlayerStatus status() {
        return current;
    }

    /**
     * Restarts the sickness severity from 0 by forgetting the current status, which the next tick recomputes. The
     * severity climbs and decays from the last status, and a death does not touch it. Without this, a player who died
     * deep in the Wilds would go on decaying from there, and {@code FrontierSickness} would grant the effects again at
     * each refresh wherever they respawned.
     *
     * <p>{@link #status()} is null until the next tick, as it is before the first one.
     */
    public void resetSicknessSeverity() {
        current = null;
    }
}
