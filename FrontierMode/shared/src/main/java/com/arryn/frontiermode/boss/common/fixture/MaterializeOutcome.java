package com.arryn.frontiermode.boss.common.fixture;

/** What {@code BossAPI.forceMaterialize} did, so that {@code /boss mob spawn} can say why. */
public enum MaterializeOutcome {
    /** A new entity was spawned at the record's spot. */
    SPAWNED,
    /** The record said it had an entity but none was present: a fresh one replaced it. */
    SPAWNED_REPLACING,
    /** The boss is alive out in the world, so it was teleported back to its spot instead. */
    TELEPORTED_HOME,
    /** No record has this id, its entry is not whole, or the level's boss data is not available yet. */
    NO_RECORD,
    /** The record is defeated, and a defeated boss is done: nothing was changed. A new boss is a new record. */
    DEFEATED,
    /** The record has no spot yet: its kind is still looking for one. */
    NOT_POSITIONED,
    /** Its site is not ready yet ({@code prepareSite} answered wait). The boss spawns by itself once it is. */
    NOT_READY,
    /** The kind spawned nothing: the body could not be created or added to the level. */
    DECLINED
}
