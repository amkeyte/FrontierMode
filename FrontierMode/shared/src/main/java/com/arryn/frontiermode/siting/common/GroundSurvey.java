package com.arryn.frontiermode.siting.common;

import com.arryn.frontiermode.core.LandHold;
import com.arryn.satchel.common.land.LandRequest;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

import java.util.List;
import java.util.Optional;

/**
 * One spot's land, built, loaded and held while whoever opened the survey reads it. The server never waits for it:
 * {@link #poll} once a tick, read the spot when it answers {@link SurveyState#READY}, then {@link #release}.
 * {@code SitingAPI.survey} opens one.
 *
 * <p>Satchel builds the land and the survey only holds it, and never before all of it is built: holding a missing chunk
 * makes the game build it, outside the pace the land builder keeps for the whole server.
 *
 * <p>It names no server type, so a fixture may keep one and a test may run one without a game. It is in memory only. A
 * release that is missed keeps the land loaded until the server stops, and nothing says so.
 */
// see wiki frontiermode/architecture/siting § Ground surveys
public final class GroundSurvey {

    /** Held land that is not loaded after this many polls never will be. */
    private static final int LOST_AFTER_POLLS = 2400;

    private final BlockPos spot;
    private final List<ChunkPos> chunks;
    private final LandHold hold;
    private final Optional<LandRequest> request;

    private boolean holding;
    private boolean released;
    private int pollsLoading;

    /**
     * @param chunks  every chunk to hold
     * @param request the land asked of Satchel for them, or empty when all of them are loaded already: they are then held
     *                from here on
     */
    public GroundSurvey(BlockPos spot, List<ChunkPos> chunks, LandHold hold, Optional<LandRequest> request) {
        this.spot = spot;
        this.chunks = List.copyOf(chunks);
        this.hold = hold;
        this.request = request;
        if (request.isEmpty()) {
            holdAll();
        }
    }

    /** The spot it was opened for. */
    public BlockPos spot() {
        return spot;
    }

    /**
     * Moves the survey on and answers where it is. A request that Satchel has cancelled ended with its level, and so does
     * the survey, which answers {@link SurveyState#BUILDING} until then.
     *
     * @throws IllegalStateException if the held land has not loaded in {@value GroundSurvey#LOST_AFTER_POLLS} polls, or if
     *                               the survey was released
     */
    public SurveyState poll() {
        if (released) {
            throw new IllegalStateException("[Siting] poll(): the survey of " + where() + " was released.");
        }
        if (!holding) {
            if (request.orElseThrow().state() != LandRequest.State.DONE) {
                return SurveyState.BUILDING;
            }
            holdAll();
        }
        if (chunks.stream().allMatch(chunk -> hold.isLoaded(chunk.toLong()))) {
            return SurveyState.READY;
        }
        pollsLoading++;
        if (pollsLoading == LOST_AFTER_POLLS) {
            throw new IllegalStateException("[Siting] poll(): the land at " + where() + " is built and held, and has not"
                    + " loaded in " + LOST_AFTER_POLLS + " polls. Its chunks: " + chunks);
        }
        return SurveyState.LOADING;
    }

    /** Cancels a request that is not over and lets the land go. A second call does nothing. */
    public void release() {
        if (released) {
            return;
        }
        released = true;
        request.filter(land -> !land.state().isOver()).ifPresent(LandRequest::cancel);
        if (holding) {
            chunks.forEach(chunk -> hold.letGo(chunk.toLong()));
        }
    }

    private void holdAll() {
        holding = true;
        chunks.forEach(chunk -> hold.hold(chunk.toLong()));
    }

    private String where() {
        return spot.getX() + ", " + spot.getZ() + " in " + hold.name();
    }
}
