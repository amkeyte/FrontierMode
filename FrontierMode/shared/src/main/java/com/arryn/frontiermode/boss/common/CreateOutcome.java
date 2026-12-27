package com.arryn.frontiermode.boss.common;

/**
 * What a kind's {@code onCreate} did: whether it wrote its own record for the boss. A rejection is logged by the kind,
 * with its reason, and nothing is written.
 */
// see wiki frontiermode/architecture/module-graph § Operation outcomes
public enum CreateOutcome {
    /** The kind wrote its record. */
    CREATED,
    /** The kind refused: an argument it cannot accept, or its own fixture not being available yet. */
    REJECTED
}
