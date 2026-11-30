package com.arryn.frontiermode.difficulty.common;

/**
 * What setting the armor adjustment switch did (wiki/frontiermode/architecture/module-graph.md § Operation outcomes).
 */
public enum ArmorSwitchSet {
    /** The switch was found and now holds the value. */
    SET,
    /** The switch could not be found: the Overworld's scope is not ready. */
    NOT_AVAILABLE
}
