package com.arryn.satchel.common.monitor;

/**
 * One tick's numbers, in nanoseconds. A tick runs from the start of one server tick to the start of the next.
 *
 * @param tick     which tick this is since the monitor began
 * @param satchel  every item together, the modules' and Satchel's own
 * @param game     the game's own work inside the tick
 * @param between  the game's work after the tick, until the next is due, less the idle time
 * @param idle     time the server slept because it had nothing to do
 * @param busy     everything but idle
 * @param behind   how late this tick started, or 0 while the server sprints
 * @param budget   the line's length for a tick
 * @param sprinting whether the server was running ticks back to back
 */
public record TickNumbers(long tick, long satchel, long game, long between, long idle, long busy, long behind,
                          long budget, boolean sprinting) {

    /** The names of {@link #values()}, in order. */
    static final String[] NAMES = {"Satchel", "game", "between ticks", "idle", "busy", "behind"};

    /** Whether the tick was busy for longer than its budget. A sprinting server has no slow tick. */
    public boolean slow() {
        return !sprinting && busy > budget;
    }

    long[] values() {
        return new long[]{satchel, game, between, idle, busy, behind};
    }
}
