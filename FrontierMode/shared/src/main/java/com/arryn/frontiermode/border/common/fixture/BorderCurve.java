package com.arryn.frontiermode.border.common.fixture;

import java.util.Objects;
import java.util.UUID;

/**
 * One named intensity curve of a Border: a shape, and how steep it is. Immutable, and the only record
 * {@link BorderCurveFixture} holds. It names its Border by {@code borderId}; {@code BorderAPI.borderOf} finds the
 * Border.
 *
 * <p>{@code purpose} is a plain string that means nothing to Border. Its consumers agree on the keys: {@code "tell"}
 * for the Tells, {@code "placement"} and {@code "difficulty"} for the Sentinels.
 *
 * <p>{@code steepness} matters only to {@code LOG}; {@code LINEAR} and {@code SQUARE} ignore it (see
 * {@code BorderCurveMath}).
 */
// see wiki frontiermode/architecture/border-curve § Data model
public final class BorderCurve {

    private final UUID id;
    private final UUID borderId;
    private final String purpose;
    private final Shape shape;
    private final double steepness;

    public BorderCurve(
            UUID id,
            UUID borderId,
            String purpose,
            Shape shape,
            double steepness
    ) {
        this.id = Objects.requireNonNull(id, "id");
        this.borderId = Objects.requireNonNull(borderId, "borderId");
        this.purpose = Objects.requireNonNull(purpose, "purpose");
        this.shape = Objects.requireNonNull(shape, "shape");
        this.steepness = steepness;
    }

    public UUID id() {
        return id;
    }

    public UUID borderId() {
        return borderId;
    }

    public String purpose() {
        return purpose;
    }

    public Shape shape() {
        return shape;
    }

    public double steepness() {
        return steepness;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof BorderCurve other)) return false;
        return id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
