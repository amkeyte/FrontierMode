package com.arryn.frontiermode.bosstell.server;

import com.arryn.frontiermode.FrontierKeys;
import com.arryn.frontiermode.bosstell.common.CompassLogic;
import com.arryn.frontiermode.bosstell.common.bundle.LastGatewayBundle;
import com.arryn.frontiermode.bosstell.common.fixture.LastGatewayFixture;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.level.LevelScope;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.Comparator;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * The gateways that lead from the End's outer islands back to its main one. A trip out always ends beside one, so the
 * last one each player was near is remembered, and none is searched for or worked out from the world seed. Any gateway
 * out there counts, whether the End generated it or a trip made it.
 */
// see wiki frontiermode/architecture/special-compass § Enchanted in the End
public final class EndGateways {

    // In chunks around the player's own: at least 32 blocks on every side, about what an elytra with rockets covers in the
    // second between two looks.
    private static final int REACH = 2;

    private EndGateways() {
    }

    /**
     * Remembers the gateway nearest to a player on the End's outer islands, and does nothing for a player anywhere else.
     * With none in sight, the one remembered stays. Server only.
     */
    public static void remember(Player player) {
        Level level = player.level();
        if (!level.dimension().equals(Level.END) || CompassLogic.isOnMainIsland(player.blockPosition())) {
            return;
        }
        inSight((ServerLevel) level, player.blockPosition()).ifPresent(gateway ->
                lastGateways(level).ifPresent(last -> last.remember(player.getUUID(), gateway)));
    }

    /** The gateway remembered for a player in the End, or empty for one who has been near none out there. Server only. */
    public static Optional<BlockPos> remembered(Player player) {
        return lastGateways(player.level()).flatMap(last -> last.of(player.getUUID()));
    }

    // Reads only the chunks that are loaded already, so it builds and loads no land.
    private static Optional<BlockPos> inSight(ServerLevel end, BlockPos from) {
        return ChunkPos.rangeClosed(new ChunkPos(from), REACH)
                .map(chunk -> end.getChunkSource().getChunkNow(chunk.x, chunk.z))
                .filter(Objects::nonNull)
                .flatMap(chunk -> chunk.getBlockEntities().entrySet().stream())
                .filter(entry -> entry.getValue().getType() == BlockEntityType.END_GATEWAY)
                .map(Map.Entry::getKey)
                .filter(gateway -> !CompassLogic.isOnMainIsland(gateway))
                .min(Comparator.comparingLong(gateway -> distanceSq(gateway, from)));
    }

    // The End's alone: TELL_JIG creates this bundle in no other level.
    private static Optional<LastGatewayFixture> lastGateways(Level level) {
        return Satchel.tryReadyScopeInfo(FrontierKeys.TELL_JIG, new LevelScope(level))
                .flatMap(info -> info.ask(FrontierKeys.LAST_GATEWAY_BUNDLE))
                .flatMap(LastGatewayBundle::lastGateway);
    }

    // Along the ground.
    private static long distanceSq(BlockPos a, BlockPos b) {
        long dx = a.getX() - b.getX();
        long dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }
}
