package com.arryn.frontiermode.border.common;

import java.util.OptionalInt;
import java.util.UUID;

/**
 * What one evaluation of a player against the level's Borders found: plain values, not persisted or synced, produced
 * only by {@link BorderPlayerLogic}.
 *
 * <p>{@code relevantLayer} and {@code nearestLayer} are separate on purpose. {@code relevantLayer} is set only when
 * {@code insideNearest} is true and is the Relevant Border's layer. {@code nearestLayer} is always set, to the Relevant
 * Border's layer or, outside every Border, to that of the Border whose edge is nearest, which is not a Relevance result
 * and must not be used as one. It is -1 when the level has no Borders.
 *
 * <p>{@code frontierDistance} is a reduction of its own over the same Borders: the least distance outside any of them,
 * 0 when the player is not in the Wilds. {@code sicknessSeverity} climbs toward a target set by
 * {@code frontierDistance} ({@link FrontierSicknessLogic}), carried on from the previous tick's snapshot.
 */
// see wiki frontiermode/architecture/border-vocabulary § Relevance,
//     wiki frontiermode/architecture/wilds § Where this lives
public record BorderPlayerEval(
        UUID nearestBorderId,
        int distanceToNearest,
        boolean insideNearest,
        OptionalInt relevantLayer,
        int nearestLayer,
        int frontierDistance,
        double sicknessSeverity
) {}
