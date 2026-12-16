package com.arryn.satchel.server.land;

import com.arryn.satchel.common.land.LandGround;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

import java.util.Comparator;
import java.util.concurrent.CompletableFuture;

/**
 * Orders a level's chunks with tickets and looks for them, so the server thread never waits for one.
 *
 * <p>
 * It asks whether a chunk is there with {@code getChunkNow} and nothing else: {@code getChunk} with {@code false}
 * still waits once the chunk is on order.
 */
final class ServerGround implements LandGround {

    /** No timeout: a ticket that expired would drop its chunk partway. */
    private static final TicketType<ChunkPos> TICKET =
            TicketType.create("satchel_land", Comparator.comparingLong(ChunkPos::toLong));

    /** The distance that makes a chunk finish generating and no more: nothing in it ticks. */
    private static final int FULL_ONLY = 0;

    private final ServerLevel level;

    ServerGround(ServerLevel level) {
        this.level = level;
    }

    @Override
    public String name() {
        return level.dimension().location().toString();
    }

    @Override
    public boolean isLoaded(long chunk) {
        return level.getChunkSource().getChunkNow(ChunkPos.getX(chunk), ChunkPos.getZ(chunk)) != null;
    }

    @Override
    public void order(long chunk) {
        ChunkPos pos = new ChunkPos(chunk);
        level.getChunkSource().addRegionTicket(TICKET, pos, FULL_ONLY, pos);
    }

    /** The game finds the ticket by type, position, distance and value, so all four match the one added. */
    @Override
    public void release(long chunk) {
        ChunkPos pos = new ChunkPos(chunk);
        level.getChunkSource().removeRegionTicket(TICKET, pos, FULL_ONLY, pos);
    }

    /** Reads the chunk's saved status and nothing else. A save still waiting to be written counts. */
    @Override
    public CompletableFuture<Boolean> isSaved(long chunk) {
        SavedStatus status = new SavedStatus();
        return level.getChunkSource().chunkScanner().scanChunk(new ChunkPos(chunk), status)
                .handle((read, failure) -> failure == null && status.isFull());
    }
}
