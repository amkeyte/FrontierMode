package com.arryn.frontiermode.boss.common;

/**
 * Why a kind's {@code onDefeat} is running (wiki/frontiermode/architecture/boss.md § What counts as a defeat).
 */
public enum DefeatCause {
    /** A death the kind judged a defeat. */
    DEATH,
    /** Forced, with no kill: {@code /boss defeat}. */
    FORCED,
    /** Given: a kind's own way for a player to end its boss without a fight. */
    GIVEN
}
