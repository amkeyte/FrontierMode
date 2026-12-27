package com.arryn.frontiermode.border.common;

import com.arryn.frontiermode.border.common.fixture.Shape;

/**
 * The curve evaluation behind {@link BorderMath#intensityAt(com.arryn.frontiermode.border.common.fixture.BorderCurve,
 * double)}, free of Minecraft types. Each shape maps {@code normalizedDistance} (0 at the Border's center, 1 at its
 * edge) to an intensity in {@code [0, 1]} that climbs toward the center:
 * <ul>
 *   <li>{@code LINEAR}: a straight-line falloff, {@code 1 - d} (ignores {@code steepness}).</li>
 *   <li>{@code LOG}: a falloff through {@code log1p}, steep near the center and flattening out toward the edge, scaled
 * by {@code steepness}.</li>
 *   <li>{@code SQUARE}: {@code 1 - d^2} (ignores {@code steepness}), which stays high near the center and drops off
 * sharply near the edge: the opposite curvature from {@code LOG}.</li>
 * </ul>
 *
 * <p>{@code normalizedDistance} is clamped into {@code [0, 1]} first, so a point outside the Border reads as "at the
 * edge".
 */
// see wiki frontiermode/architecture/border-curve § Evaluation: BorderMath, not a service class
public final class BorderCurveMath {

    private BorderCurveMath() {}

    public static double intensityAt(Shape shape, double steepness, double normalizedDistance) {
        double d = Math.max(0.0, Math.min(1.0, normalizedDistance));

        double intensity;
        switch (shape) {
            case LINEAR -> intensity = 1.0 - d;
            case LOG -> {
                double k = Math.max(steepness, 1e-6);
                intensity = 1.0 - (Math.log1p(d * k) / Math.log1p(k));
            }
            case SQUARE -> intensity = 1.0 - (d * d);
            default -> throw new IllegalArgumentException("Unhandled Shape: " + shape);
        }

        return Math.max(0.0, Math.min(1.0, intensity));
    }
}
