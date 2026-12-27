package com.arryn.frontiermode.border.common;

/**
 * The {@link TargetRef} kinds that resolve through {@link TargetResolverRegistry}. {@code RawPos} has no entry: it
 * carries its own answer.
 */
// see wiki frontiermode/architecture/discovery-systems § Navigation lives in Border
public enum TargetType {
    BOSS,
    BORDER,
    STRUCTURE
}
