package com.arryn.frontiermode.border.common;

import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.border.common.fixture.Border;
import com.arryn.frontiermode.border.common.fixture.BorderPlayerStatus;
import com.arryn.frontiermode.border.common.fixture.BorderPlayerStatusFixture;
import net.minecraft.core.BlockPos;

import java.util.Comparator;
import java.util.List;
import java.util.OptionalInt;

/**
 * Works out a {@link BorderPlayerEval} from the level's Borders and a player's position. It holds no state, changes
 * nothing and builds no authoritative object.
 */
public final class BorderPlayerLogic {

    /**
     * {@code previous} is the player's last {@link BorderPlayerStatus}, or {@code null} on a first evaluation or after
     * a respawn. Only {@code sicknessSeverity} reads it, since its climb carries from tick to tick;
     * {@link BorderPlayerStatusFixture} is what holds it between ticks.
     */
    public BorderPlayerEval evaluate(
            List<Border> borders,
            BlockPos pos,
            BorderPlayerStatus previous
    ) {
        double previousSeverity = previous != null ? previous.sicknessSeverity() : 0.0;

        if (pos == null || borders == null || borders.isEmpty()) {
            // No Borders to measure against: the player counts as not in the Wilds, and the severity decays toward 0
            // as it does on any tick with a distance of 0.
            double decayed = FrontierSicknessLogic.climbSeverity(previousSeverity, 0.0, BorderConstants.SICKNESS_CLIMB_RATE);
            return new BorderPlayerEval(
                    null,
                    Integer.MAX_VALUE,
                    false,
                    OptionalInt.empty(),
                    -1,
                    0,
                    decayed
            );
        }

        // The distance past the Frontier (wilds.md § Frontier is a computed aggregate, not stored state). Every
        // Border counts, not only those the player is inside. distanceOutside is 0 for a Border that holds the point,
        // so a player inside any Border reads 0.
        int frontierDistance = borders.stream()
                .mapToInt(b -> BorderAPI.MATH.distanceOutside(pos, b.center(), b.radius()))
                .min()
                .orElse(0);

        double target = FrontierSicknessLogic.severityTarget(frontierDistance, BorderConstants.SICKNESS_TARGET_SCALE);
        double sicknessSeverity = FrontierSicknessLogic.climbSeverity(previousSeverity, target, BorderConstants.SICKNESS_CLIMB_RATE);

        // A player deep in a grown path can be inside several Borders at once. The one with the smallest
        // distanceToSurface is the wrong pick: a bigger radius makes that number more negative, so it would be the
        // outermost. BorderRules.getRelevant is the one place Relevance is decided: lowest layer, then nearest center.
        List<Border> containing = borders.stream()
                .filter(b -> BorderAPI.MATH.isInside(b, pos))
                .toList();

        Border relevant = BorderRules.getRelevant(containing, pos);

        if (relevant != null) {
            // Inside a Border, the Relevant one is also reported as the nearest.
            return new BorderPlayerEval(
                    relevant.id(),
                    BorderAPI.MATH.distanceToSurface(relevant, pos),
                    true,
                    OptionalInt.of(relevant.layer()),
                    relevant.layer(),
                    frontierDistance,
                    sicknessSeverity
            );
        }

        // Outside every Border there is no Relevant one, so the nearest is the one whose edge is closest.
        Border nearest = borders.stream()
                .min(Comparator.comparingInt(
                        b -> BorderAPI.MATH.distanceToSurface(b, pos)
                ))
                .orElseThrow();

        // relevantLayer stays empty; nearestLayer is the fallback's layer and not a Relevance result.
        return new BorderPlayerEval(
                nearest.id(),
                BorderAPI.MATH.distanceToSurface(nearest, pos),
                false,
                OptionalInt.empty(),
                nearest.layer(),
                frontierDistance,
                sicknessSeverity
        );
    }
}
