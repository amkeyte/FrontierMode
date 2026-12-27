package com.arryn.frontiermode.border.common.fixture;

/** The falloff a {@link BorderCurve} is evaluated as. {@code BorderCurveMath} has each one's formula. */
// see wiki frontiermode/architecture/border-curve § Data model
public enum Shape {
    LINEAR,
    LOG,
    SQUARE
}
