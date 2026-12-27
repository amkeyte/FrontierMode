package com.arryn.frontiermode.core;

/**
 * Whether a mob enters a module's presence: what a {@code Presence.Hooks.adopt} answers, and what the code that decides
 * a mob belongs there answers.
 */
// see wiki frontiermode/architecture/module-graph § Operation outcomes
public enum Adoption {
    /** The mob belongs in presence. */
    ADOPT,
    /** The mob is left out. */
    LEAVE_OUT
}
