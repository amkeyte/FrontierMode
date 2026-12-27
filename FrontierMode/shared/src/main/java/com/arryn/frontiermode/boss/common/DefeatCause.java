package com.arryn.frontiermode.boss.common;

/** Why a kind's {@code onDefeat} is running. */
// see wiki frontiermode/architecture/boss/lifecycle § What counts as a defeat
public enum DefeatCause {
    /** A death the kind judged a defeat. */
    DEATH,
    /** Forced, with no kill: {@code /boss defeat}. */
    FORCED,
    /** Given: a kind's own way for a player to end its boss without a fight. */
    GIVEN
}
