package com.arryn.frontiermode.border.common;

/** What setting the Frontier Sickness switch did. */
// see wiki frontiermode/architecture/module-graph § Operation outcomes
public enum SwitchSet {
    /** The switch was found and now holds the value. */
    SET,
    /** The switch could not be found: the Overworld's scope is not ready. */
    NOT_AVAILABLE
}
