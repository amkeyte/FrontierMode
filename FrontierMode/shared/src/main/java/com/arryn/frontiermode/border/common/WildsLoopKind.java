package com.arryn.frontiermode.border.common;

/**
 * The kinds of the low loop (wiki wilds.md § The low loop): the base, which always plays in the Wilds, and eight that
 * follow the land. {@code OCEAN} and {@code UNDERWATER} have no sound until their files exist; they are chosen all the
 * same, so only the base plays there.
 */
public enum WildsLoopKind {
    SCOURGE, FOREST, SWAMP, DESERT, SNOW, CAVES, OCEAN, UNDERWATER, OTHER
}
