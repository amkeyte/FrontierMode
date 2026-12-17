package com.arryn.satchel.common.monitor;

/** The monitor's fixed numbers. */
public final class MonitorRules {

    /** Ticks in one part of the window. */
    public static final int PART_TICKS = 100;

    /** Parts in the window. */
    public static final int PARTS = 12;

    /** Ticks the window holds, and ticks between two minute lines. */
    public static final int MINUTE_TICKS = PART_TICKS * PARTS;

    /** At most one slow tick line is written in this many ticks. */
    public static final int SLOW_LINE_EVERY_TICKS = 100;

    /** A hold on the server thread shorter than this, in nanoseconds, is not a wait. */
    public static final long WAIT_MIN_NANOS = 100_000L;

    /** Names kept per kind. Past it, new ones share an item called {@link #OTHER}. */
    public static final int MAX_ITEMS = 4096;

    /** The shared item for names past {@link #MAX_ITEMS}. */
    public static final String OTHER = "other";

    /** Items a slow tick line and a minute line show. */
    public static final int LINE_ITEMS = 5;

    /** Items {@code /satchel monitor} shows. */
    public static final int COMMAND_ITEMS = 10;

    /** The game's section for the time after a tick, until the next one is due. Both lines name it so. */
    public static final String GAP_SECTION = "nextTickWait";

    private MonitorRules() {}
}
