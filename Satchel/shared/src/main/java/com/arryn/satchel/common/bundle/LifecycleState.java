package com.arryn.satchel.common.bundle;

/** Where a {@link SatchelBundle} is in its life, in the order the states come. */
public enum LifecycleState {
    /** Built, and still taking the fixtures it is declared with. */
    CONSTRUCTED,
    /**
     * Its fixtures are attached. It waits here until what it {@linkplain SatchelBundle#required() requires}
     * is met.
     */
    CREATED,
    /**
     * What it requires is met and its fixtures have been told. A short step on the way to {@link #ACTIVE}.
     */
    LOADED,
    /** In use: it ticks, saves and syncs. */
    ACTIVE,
    /** Its scope is unloading and its fixtures are being told. */
    DESTROYING,
    /** Finished. It never leaves this state. */
    DESTROYED
}
