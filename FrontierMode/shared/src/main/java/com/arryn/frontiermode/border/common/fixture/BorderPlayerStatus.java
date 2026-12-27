package com.arryn.frontiermode.border.common.fixture;

import java.util.OptionalInt;
import java.util.UUID;

/**
 * A player's border status at one tick. Only {@link BorderPlayerStatusFixture} makes one.
 *
 * <p>{@code relevantLayer} is the one to read for ambient difficulty; {@code nearestLayer} is not a Relevance result
 * outside every Border. See {@link com.arryn.frontiermode.border.common.BorderPlayerEval} for both.
 */
public final class BorderPlayerStatus {

    private final BorderPlayerStatusFixture authority;

    private final UUID playerId;
    private final UUID nearestBorderId;
    private final int distanceToNearest;
    private final boolean insideNearest;
    private final OptionalInt relevantLayer;
    private final int nearestLayer;
    private final int frontierDistance;
    private final double sicknessSeverity;

    BorderPlayerStatus(
            BorderPlayerStatusFixture authority,
            UUID playerId,
            UUID nearestBorderId,
            int distanceToNearest,
            boolean insideNearest,
            OptionalInt relevantLayer,
            int nearestLayer,
            int frontierDistance,
            double sicknessSeverity
    ) {
        this.authority = authority;
        this.playerId = playerId;
        this.nearestBorderId = nearestBorderId;
        this.distanceToNearest = distanceToNearest;
        this.insideNearest = insideNearest;
        this.relevantLayer = relevantLayer;
        this.nearestLayer = nearestLayer;
        this.frontierDistance = frontierDistance;
        this.sicknessSeverity = sicknessSeverity;
    }

    // ----------------------------
    // Identity / authority
    // ----------------------------

    public UUID playerId() {
        return playerId;
    }

    BorderPlayerStatusFixture authority() {
        return authority;
    }

    // ----------------------------
    // Read-only state
    // ----------------------------

    public UUID nearestBorderId() {
        return nearestBorderId;
    }

    public int distanceToNearest() {
        return distanceToNearest;
    }

    public boolean insideNearest() {
        return insideNearest;
    }

    public OptionalInt relevantLayer() {
        return relevantLayer;
    }

    public int nearestLayer() {
        return nearestLayer;
    }

    /** How many blocks past the Frontier the player is; 0 when not in the Wilds. */
    // see wiki frontiermode/architecture/wilds § The distance-to-Frontier query
    public int frontierDistance() {
        return frontierDistance;
    }

    /** The player's Frontier Sickness severity now, with no ceiling. See {@code FrontierSicknessLogic}. */
    public double sicknessSeverity() {
        return sicknessSeverity;
    }
}
