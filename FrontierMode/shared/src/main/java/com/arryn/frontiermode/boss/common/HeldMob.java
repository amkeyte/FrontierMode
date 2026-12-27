package com.arryn.frontiermode.boss.common;

import com.arryn.frontiermode.core.LandHold;

/**
 * Keeps one mob loaded with nobody near it, by holding the chunk it stands in, and says when it is missing and when it
 * stands still. It is told once a tick where the mob is, by {@link #follow}, or asked where it went, by {@link #look}.
 *
 * <p>It takes plain values and names no boss, no server type and no mob, so a test can try it without a game. Chunks are
 * named by {@code ChunkPos.toLong}. A missed {@link #release} keeps the chunk loaded until the server stops.
 */
// see wiki frontiermode/architecture/boss/held-bodies § HeldMob
public final class HeldMob {

    /** A chunk whose mobs are not in after this many looks never will be. */
    private static final int LOST_AFTER_LOOKS = 2400;

    private final LandHold hold;

    private boolean holding;
    private long chunk;

    private int looks;

    // The mob's clock as it was last told, which counts only while clockKnown is true: a mob just loaded starts at zero.
    private boolean clockKnown;
    private int clock;
    private boolean stoodStill = true;

    public HeldMob(LandHold hold) {
        this.hold = hold;
    }

    /**
     * The mob is in the level: holds the chunk it is in.
     *
     * @param clock its {@code tickCount}, which moves only when the game ticks it
     */
    public void follow(long chunk, int clock) {
        holdOnly(chunk);
        looks = 0;
        stoodStill = !clockKnown || clock == this.clock;
        this.clock = clock;
        clockKnown = true;
    }

    /**
     * The mob is not in the level: holds the chunk it was last in, and answers whether it is still on its way. Asked only
     * while the mob is not there, so a chunk that is loaded with its mobs does not have it.
     */
    public MobLook look(long chunk) {
        holdOnly(chunk);
        forgetClock();
        looks++;
        return hold.mobsLoaded(chunk) || looks >= LOST_AFTER_LOOKS ? MobLook.MISSING : MobLook.LOADING;
    }

    /**
     * Whether the mob's clock stood still since it was last followed. Yes until the clock first moves, so a mob that has
     * just been loaded counts as standing still.
     */
    public boolean inStasis() {
        return stoodStill;
    }

    /** Lets the chunk go. A second call does nothing, and a mob that is followed or looked for afterwards is held again. */
    public void release() {
        if (holding) {
            holding = false;
            hold.letGo(chunk);
        }
        looks = 0;
        forgetClock();
    }

    private void forgetClock() {
        clockKnown = false;
        stoodStill = true;
    }

    // The new chunk is held before the old one is let go, so the mob is never without.
    private void holdOnly(long next) {
        if (holding && next == chunk) {
            return;
        }
        hold.hold(next);
        if (holding) {
            hold.letGo(chunk);
        }
        holding = true;
        chunk = next;
    }
}
