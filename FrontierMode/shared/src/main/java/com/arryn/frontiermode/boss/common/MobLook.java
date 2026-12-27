package com.arryn.frontiermode.boss.common;

/** What {@link HeldMob#look} found of a mob that is not in the level. */
// see wiki frontiermode/architecture/boss/held-bodies § HeldMob
public enum MobLook {

    /** The chunk it was last in, or the mobs saved with that chunk, are still loading. */
    LOADING,

    /** They are loaded and it is not there, or they never will be. */
    MISSING
}
