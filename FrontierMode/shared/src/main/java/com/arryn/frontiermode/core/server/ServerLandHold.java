package com.arryn.frontiermode.core.server;

import com.arryn.frontiermode.core.LandHold;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import java.util.UUID;

/**
 * The game's {@link LandHold}, made of chunk tickets.
 *
 * <p>It asks whether a chunk is there with {@code getChunkNow} and nothing else, because {@code getChunk} with
 * {@code false} still waits once the chunk is on order.
 */
// see wiki frontiermode/architecture/core § Land holds
@PlatformBound(reason = "chunk ticket")
public final class ServerLandHold implements LandHold {

    /** No timeout: a ticket that expired would drop its chunk under the owner. */
    private static final TicketType<UUID> TICKET = TicketType.create("frontiermode_hold", UUID::compareTo);

    /** The distance that loads a chunk in full and no more: nothing in it ticks. */
    private static final int FULL_ONLY = 0;

    private final ServerLevel level;

    /** The value on this hold's tickets, which keeps them apart from another owner's on the same chunk. */
    private final UUID owner = UUID.randomUUID();

    private ServerLandHold(ServerLevel level) {
        this.level = level;
    }

    /** A new hold on {@code level}'s chunks, for one owner. On the server thread only. */
    public static LandHold of(Level level) {
        Satchel.requireServer();
        return new ServerLandHold((ServerLevel) level);
    }

    @Override
    public boolean isLoaded(long chunk) {
        return level.getChunkSource().getChunkNow(ChunkPos.getX(chunk), ChunkPos.getZ(chunk)) != null;
    }

    /** Both are asked: for a moment after a chunk is dropped, its mobs still count as loaded. */
    @Override
    public boolean mobsLoaded(long chunk) {
        return isLoaded(chunk) && level.areEntitiesLoaded(chunk);
    }

    @Override
    public void hold(long chunk) {
        level.getChunkSource().addRegionTicket(TICKET, new ChunkPos(chunk), FULL_ONLY, owner);
    }

    /** The game finds the ticket by type, position, distance and value, so all four match the one added. */
    @Override
    public void letGo(long chunk) {
        level.getChunkSource().removeRegionTicket(TICKET, new ChunkPos(chunk), FULL_ONLY, owner);
    }

    @Override
    public String name() {
        return level.dimension().location().toString();
    }
}
