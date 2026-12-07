package com.arryn.frontiermode.border.common;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure, Minecraft-type-free XZ geometry backing {@link BorderMath#distanceTo(net.minecraft.core.BlockPos, net.minecraft.core.BlockPos)}
 * and {@link BorderMath#direction(net.minecraft.core.BlockPos, net.minecraft.core.BlockPos)} --
 * split out purely so it can be unit-tested directly: this project's test sourceSet has no
 * Minecraft userdev classes on its classpath (see Satchel's {@code TickDelayTest} and
 * {@code TickThrottlerTest} for the "plain-JUnit, no mocking" precedent), so the
 * correctness-sensitive math has to live somewhere that doesn't import {@code BlockPos} at all.
 * {@link BorderMath}'s own public methods are thin {@code BlockPos}-unwrapping wrappers over this
 * class -- this class is never meant to be called directly outside {@link BorderMath}.
 */
public final class BorderMathLogic {

    private BorderMathLogic() {}

    /**
     * Straight-line XZ distance between {@code (x1,z1)} and {@code (x2,z2)}.
     */
    public static double distanceTo(double x1, double z1, double x2, double z2) {
        double dx = x2 - x1;
        double dz = z2 - z1;
        return Math.sqrt(dx * dx + dz * dz);
    }

    /**
     * Normalized XZ direction from {@code (x1,z1)} to {@code (x2,z2)}, returned as
     * {@code {dx, dz}}. {@code {0, 0}} when the two points coincide -- there is no direction
     * between a point and itself.
     */
    public static double[] direction(double x1, double z1, double x2, double z2) {
        double dx = x2 - x1;
        double dz = z2 - z1;
        double len = Math.sqrt(dx * dx + dz * dz);

        if (len == 0.0) {
            return new double[] {0.0, 0.0};
        }

        return new double[] {dx / len, dz / len};
    }

    // ------------------------------------------------------------------
    // distance-to-edge, the shared core
    // behind both BorderMath.distanceToSurface() (signed -- negative means inside) and
    // BorderMath.distanceOutside() (clamped to 0 at/inside the edge). Split out here for the same
    // unit-testability reason distanceTo()/direction() already are: a plain double formula, no
    // BlockPos/Border on this project's test classpath.
    // Works from a real (non-squared) center distance, since the radius it is compared against
    // is linear.
    // ------------------------------------------------------------------

    /**
     * Signed distance from a point already {@code distanceToCenter} blocks from a circle's
     * center to that circle's edge -- negative when the point is inside, zero exactly on the
     * edge, positive outside.
     */
    public static double distanceToEdge(double distanceToCenter, double radius) {
        return distanceToCenter - radius;
    }

    /**
     * Border radius at 1-based path position {@code pathPosition}, growing in waves (border.md §
     * Radius: growth in waves): {@code round(base x f(0) x ... x f(p-1))}, where each wave is a
     * half-cosine sweep of {@code waveLength} steps from {@code 1 + amplitude} down to exactly 1.0.
     * Computed from the base every time, so rounding never accumulates. A position below 1 is
     * treated as 1. {@code waveLength} must be at least 2.
     */
    public static long waveRadius(int base, double amplitude, int waveLength, int pathPosition) {
        double radius = base;
        for (int step = 0; step < Math.max(pathPosition, 1); step++) {
            int stepInWave = step % waveLength;
            double sweep = (1.0 + Math.cos(Math.PI * stepInWave / (waveLength - 1))) / 2.0;
            radius *= 1.0 + amplitude * sweep;
        }
        return Math.round(radius);
    }

    /**
     * A path position's step within its growth wave, 1 to {@code waveLength}:
     * {@code ((pathPosition - 1) mod waveLength) + 1}. Step {@code waveLength} is the wave's last,
     * flat Border. A position below 1 is treated as 1, as in {@link #waveRadius}.
     */
    public static int waveStep(int pathPosition, int waveLength) {
        return (Math.max(pathPosition, 1) - 1) % waveLength + 1;
    }

    // ------------------------------------------------------------------
    // The Frontier line: every stretch of Border edge that no other Border covers
    // (wilds.md § Near the Frontier line).
    // ------------------------------------------------------------------

    /** One Border's disc in X/Z. */
    public record Disc(double x, double z, double radius) {}

    /** How far inside another disc a point of an edge must be to count as covered. */
    private static final double COVERED_BY = 1e-6;

    /**
     * Whether some point of the line lies within {@code reach} of {@code (x,z)}, on either side of
     * it. The line's point nearest a spot is either the nearest point on one disc's edge or a point
     * where two edges cross, so only those are tested.
     */
    public static boolean lineWithin(List<Disc> discs, double x, double z, double reach) {
        // Only a disc whose edge passes within reach can carry a line point within reach.
        List<Disc> sources = new ArrayList<>();
        for (Disc disc : discs) {
            double centreDistance = distanceTo(x, z, disc.x(), disc.z());
            if (Math.abs(distanceToEdge(centreDistance, disc.radius())) <= reach) {
                sources.add(disc);
            }
        }

        for (Disc source : sources) {
            if (onLine(discs, nearestOnEdge(source, x, z))) {
                return true;
            }
        }

        for (int i = 0; i < sources.size(); i++) {
            for (int j = i + 1; j < sources.size(); j++) {
                for (double[] crossing : edgeCrossings(sources.get(i), sources.get(j))) {
                    if (distanceTo(x, z, crossing[0], crossing[1]) <= reach && onLine(discs, crossing)) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    /** The point of {@code disc}'s edge nearest {@code (x,z)}; any one of them from the centre itself. */
    private static double[] nearestOnEdge(Disc disc, double x, double z) {
        double[] ray = direction(disc.x(), disc.z(), x, z);
        if (ray[0] == 0.0 && ray[1] == 0.0) {
            ray = new double[] {1.0, 0.0};
        }
        return new double[] {disc.x() + ray[0] * disc.radius(), disc.z() + ray[1] * disc.radius()};
    }

    /** The points where two edges cross or touch: none, or two (the same one twice when they touch). */
    private static List<double[]> edgeCrossings(Disc a, Disc b) {
        double apart = distanceTo(a.x(), a.z(), b.x(), b.z());
        if (apart == 0.0
                || apart > a.radius() + b.radius()
                || apart < Math.abs(a.radius() - b.radius())) {
            return List.of();
        }

        double along = (a.radius() * a.radius() - b.radius() * b.radius() + apart * apart) / (2.0 * apart);
        double aside = Math.sqrt(Math.max(0.0, a.radius() * a.radius() - along * along));
        double[] toB = direction(a.x(), a.z(), b.x(), b.z());
        double midX = a.x() + toB[0] * along;
        double midZ = a.z() + toB[1] * along;

        return List.of(
                new double[] {midX - toB[1] * aside, midZ + toB[0] * aside},
                new double[] {midX + toB[1] * aside, midZ - toB[0] * aside});
    }

    /** A point of an edge is on the line when no disc holds it strictly inside. */
    private static boolean onLine(List<Disc> discs, double[] point) {
        for (Disc disc : discs) {
            if (distanceTo(point[0], point[1], disc.x(), disc.z()) < disc.radius() - COVERED_BY) {
                return false;
            }
        }
        return true;
    }
}
