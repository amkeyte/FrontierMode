package com.arryn.frontiermode.boss.common;

/**
 * What a kind's {@link BossKind#prepareSite} answers before the spawn: the site is {@link #READY}, or the
 * base should {@link #WAIT} and ask again next tick.
 */
// see wiki frontiermode/architecture/boss/lifecycle § Spawn
public enum SiteOutcome {

    /** The site is prepared and the position's chunk is loaded; the base spawns the mob now. */
    READY,

    /** The site is not ready yet; the base does nothing this tick and asks again next tick. */
    WAIT
}
