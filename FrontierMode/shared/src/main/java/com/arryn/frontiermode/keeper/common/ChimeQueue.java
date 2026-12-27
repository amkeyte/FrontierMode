package com.arryn.frontiermode.keeper.common;

import java.util.ArrayList;
import java.util.List;

/**
 * The pings of a Keeper's fall that have not played yet: each a position and the level game time it is due. Kept on the
 * Keeper fixture, which neither saves nor sends it, so a ping still waiting when the level unloads or the world stops
 * is lost and nothing owes it. Plain logic with no Minecraft type, so that what is due when can be tested.
 */
// see wiki frontiermode/architecture/keeper/defeat § The fall: burst and chime
public final class ChimeQueue {

    /** One ping still to play: where, and the level game time it is due. */
    public record Ping(double x, double y, double z, long dueTick) {
    }

    private final List<Ping> waiting = new ArrayList<>();

    /** Adds a ping due at level game time {@code dueTick}. */
    public void queue(double x, double y, double z, long dueTick) {
        waiting.add(new Ping(x, y, z, dueTick));
    }

    /**
     * Takes every ping due at {@code gameTime} or earlier out of the queue and returns them, in the order they were
     * queued. A ping not yet due stays.
     */
    public List<Ping> takeDue(long gameTime) {
        List<Ping> due = new ArrayList<>();
        for (Ping ping : waiting) {
            if (ping.dueTick() <= gameTime) {
                due.add(ping);
            }
        }
        waiting.removeAll(due);
        return due;
    }

    /** How many pings are still waiting. */
    public int waiting() {
        return waiting.size();
    }
}
