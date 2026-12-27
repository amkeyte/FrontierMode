package com.arryn.frontiermode.border.common;

import com.arryn.frontiermode.border.common.fixture.Border;
import com.arryn.frontiermode.border.common.fixture.BorderCurve;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Objects;

/**
 * Border's geometry: containment, distance, random points and the evaluation of a {@link BorderCurve}.
 *
 * <p>All of it works in X/Z only. Y is ignored on purpose, so that the math matches the Borders as rendered: a Border
 * is a full-height cylinder.
 *
 * <p>Public because Border's own sub-packages use it, not for other modules: those call {@code BorderAPI.MATH}. The
 * compiler cannot hold that, since {@link com.arryn.frontiermode.border.BorderAPI} is in another package.
 */
public final class BorderMath {

    private BorderMath() {}

    /**
     * Returns true if {@code pos} lies inside or exactly on the border.
     * Uses true Euclidean distance in X/Z space.
     */
    public static boolean isInside(Border border, BlockPos pos) {
        if (border == null || pos == null) {
            return false;
        }

        return isInside(border.radius(), pos, border.center());
    }

    /**
     * Returns true if {@code pos} lies within {@code range} (inclusive),
     * measured in X/Z space from {@code center}.
     * <p>
     * Y is intentionally ignored.
     */
    public static boolean isInside(int range, BlockPos pos, BlockPos center) {
        if (pos == null || center == null) {
            return false;
        }

        double dx = pos.getX() - center.getX();
        double dz = pos.getZ() - center.getZ();

        return (dx * dx + dz * dz) <= (range * range);
    }


    /**
     * Returns the signed distance from {@code pos} to the border surface.
     * <p>
     * - negative → inside the border (how far inside)
     * - 0 → exactly on the border
     * - positive → outside the border (how far outside)
     * <p>
     * Distance is computed in X/Z space only.
     *
     * <p>Computed from a real center distance via {@link BorderMathLogic#distanceToEdge}, the same
     * pure core {@link #distanceOutside} below shares.
     */
    public static int distanceToSurface(Border border, BlockPos pos) {
        if (border == null || pos == null) {
            return 0;
        }

        double centerDistance = BorderMathLogic.distanceTo(
                pos.getX(), pos.getZ(), border.center().getX(), border.center().getZ());

        return (int) Math.round(BorderMathLogic.distanceToEdge(centerDistance, border.radius()));
    }

    /**
     * How far {@code p} is outside the disc of {@code center} and {@code radius}: 0 inside or on it, the X/Z gap
     * otherwise, rounded up to a whole block so a point outside never reads 0. Unlike {@link #distanceToSurface} it is
     * never negative, which is what the distance to the Frontier needs: that is a minimum over every Border, and a
     * point inside one must count as 0 there and not as a large negative number.
     */
    // see wiki frontiermode/architecture/wilds § The distance-to-Frontier query
    public static int distanceOutside(BlockPos p, BlockPos center, int radius) {
        if (p == null || center == null) {
            return 0;
        }

        double centerDistance = BorderMathLogic.distanceTo(p.getX(), p.getZ(), center.getX(), center.getZ());
        // Rounded up, not to the nearest: the result is 0 only for a point on or inside the disc, as
        // isInside answers, and any point outside reads at least 1.
        return (int) Math.ceil(Math.max(0.0, BorderMathLogic.distanceToEdge(centerDistance, radius)));
    }

    /** {@link BorderMathLogic#lineWithin} over these Borders, from {@code pos} in X/Z. */
    public static boolean lineWithin(List<Border> borders, BlockPos pos, int reach) {
        Objects.requireNonNull(borders, "borders");
        Objects.requireNonNull(pos, "pos");

        List<BorderMathLogic.Disc> discs = borders.stream()
                .map(b -> new BorderMathLogic.Disc(b.center().getX(), b.center().getZ(), b.radius()))
                .toList();
        return BorderMathLogic.lineWithin(discs, pos.getX(), pos.getZ(), reach);
    }

    /** See {@link BorderMathLogic#waveRadius}. */
    public static long waveRadius(int base, double amplitude, int waveLength, int pathPosition) {
        return BorderMathLogic.waveRadius(base, amplitude, waveLength, pathPosition);
    }

    public static double distanceSqToCenter(Border border, BlockPos pos) {
        double dx = pos.getX() - border.center().getX();
        double dz = pos.getZ() - border.center().getZ();
        return dx * dx + dz * dz;
    }

    /**
     * A random point within {@code radius} of {@code center} in X/Z, uniform over the disk's area: the square root in
     * the radial draw keeps the points from crowding the center.
     *
     * <p>The result's Y is {@code center}'s and means nothing. A caller that needs the ground finds it once the
     * column's chunk is loaded.
     */
    public static BlockPos randomPointInDisk(RandomSource rng, BlockPos center, int radius) {
        if (center == null) {
            throw new IllegalArgumentException("center must not be null");
        }
        if (radius < 0) {
            throw new IllegalArgumentException("radius must not be negative: " + radius);
        }

        double angle = rng.nextDouble() * Math.PI * 2.0;
        double dist = Math.sqrt(rng.nextDouble()) * radius;

        int dx = (int) Math.round(Math.cos(angle) * dist);
        int dz = (int) Math.round(Math.sin(angle) * dist);

        return new BlockPos(
                center.getX() + dx,
                center.getY(),
                center.getZ() + dz
        );
    }

    /**
     * Like {@link #randomPointInDisk}, but leaves out everything inside {@code innerRadius}: uniform by area across the
     * ring from {@code innerRadius} to {@code outerRadius}. X and Z are cut toward the center, not rounded, so no point
     * is farther from {@code center} than {@code outerRadius}; one near the inner edge may land just inside it.
     */
    public static BlockPos randomPointInAnnulus(RandomSource rng, BlockPos center, int innerRadius, int outerRadius) {
        if (center == null) {
            throw new IllegalArgumentException("center must not be null");
        }
        if (innerRadius < 0) {
            throw new IllegalArgumentException("innerRadius must not be negative: " + innerRadius);
        }
        if (outerRadius < innerRadius) {
            throw new IllegalArgumentException(
                    "outerRadius must not be less than innerRadius: " + outerRadius + " < " + innerRadius);
        }

        double angle = rng.nextDouble() * Math.PI * 2.0;
        double innerSq = (double) innerRadius * innerRadius;
        double outerSq = (double) outerRadius * outerRadius;
        double dist = Math.sqrt(innerSq + rng.nextDouble() * (outerSq - innerSq));

        // Cut toward the center, not rounded: a draw at the rim must not land a block past it.
        int dx = (int) (Math.cos(angle) * dist);
        int dz = (int) (Math.sin(angle) * dist);

        return new BlockPos(
                center.getX() + dx,
                center.getY(),
                center.getZ() + dz
        );
    }

    // Navigator's two point-to-point primitives (discovery-systems.md § Navigation lives in Border). They know
    // nothing of players or target types. "Nearest of several candidates" is a min() at the caller, which knows which
    // candidates count.

    /**
     * Straight-line XZ distance between {@code a} and {@code b}. Y is ignored, per this class's
     * own contract.
     */
    public static double distanceTo(BlockPos a, BlockPos b) {
        Objects.requireNonNull(a, "a");
        Objects.requireNonNull(b, "b");

        return BorderMathLogic.distanceTo(a.getX(), a.getZ(), b.getX(), b.getZ());
    }

    /**
     * Normalized XZ direction from {@code from} to {@code to}, as a {@link Vec3} with
     * {@code y=0}. {@link Vec3#ZERO} when the two points coincide -- there is no direction
     * between a point and itself.
     */
    public static Vec3 direction(BlockPos from, BlockPos to) {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");

        double[] d = BorderMathLogic.direction(from.getX(), from.getZ(), to.getX(), to.getZ());
        return new Vec3(d[0], 0.0, d[1]);
    }

    // BorderCurve evaluation (border-curve.md § Evaluation). The curve is data and this is pure math: it knows
    // nothing of what a curve is for, only how a shape and a distance make a number.

    /**
     * The shape function core: {@code normalizedDistance} (0 at the border's center, 1 at its
     * edge) mapped through {@code descriptor}'s shape into an intensity in {@code [0, 1]}.
     */
    public static double intensityAt(BorderCurve descriptor, double normalizedDistance) {
        Objects.requireNonNull(descriptor, "descriptor");

        return BorderCurveMath.intensityAt(descriptor.shape(), descriptor.steepness(), normalizedDistance);
    }

    /**
     * The intensity of {@code descriptor} at {@code point}, where {@code normalizedDistance} is the
     * distance from {@code border}'s center over its radius.
     */
    public static double intensityAt(Border border, BorderCurve descriptor, BlockPos point) {
        Objects.requireNonNull(border, "border");
        Objects.requireNonNull(point, "point");

        double normalizedDistance = distanceTo(border.center(), point) / border.radius();
        return intensityAt(descriptor, normalizedDistance);
    }

}
