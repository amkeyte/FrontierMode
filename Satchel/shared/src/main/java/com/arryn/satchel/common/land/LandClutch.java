package com.arryn.satchel.common.land;

/**
 * How many chunks may be on order at once, from how the server is doing: it lets go at once and takes up slowly.
 * Plain numbers in and out, one call a tick.
 */
public final class LandClutch {

    private int limit = 1;
    private int spareTicks;
    private int lateTicks;

    /**
     * One tick's answer: how many chunks may be on order, 0 when no new order may be placed.
     *
     * @param headroomMillis the milliseconds until the next tick is due, below zero when the server is behind
     * @param maximum        the most the limit may reach; 0 holds every new order
     * @param onOrder        how many chunks were on order when the tick began, so the limit only rises while all of
     *                       it is in use
     */
    public int allow(long headroomMillis, int maximum, int onOrder) {
        if (maximum == 0) return 0;

        boolean spare = headroomMillis >= LandRules.SPARE_HEADROOM_MILLIS && onOrder >= limit;
        spareTicks = spare ? spareTicks + 1 : 0;
        if (spareTicks == LandRules.SPARE_TICKS_PER_STEP) {
            limit++;
            spareTicks = 0;
        }

        if (headroomMillis <= 0) {
            if (lateTicks % LandRules.LATE_TICKS_PER_STEP == 0) limit = Math.max(1, limit / 2);
            lateTicks++;
        } else {
            lateTicks = 0;
        }

        limit = Math.min(limit, maximum);
        return headroomMillis < -LandRules.HOLD_BEHIND_MILLIS ? 0 : limit;
    }

    /** The limit as it stands, whether or not orders are held. */
    public int limit() {
        return limit;
    }

    /** Back to one order, as at the start of a server run. */
    public void reset() {
        limit = 1;
        spareTicks = 0;
        lateTicks = 0;
    }
}
