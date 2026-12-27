package com.arryn.satchel.server.lifecycle;

import com.arryn.satchel.common.platform.PlatformBound;
import com.arryn.satchel.common.jig.guts.ForgeEgress;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Server-side {@link ForgeEgress}: {@code ServerLevel#getEntity(UUID)}, backed by the server's
 * own entity index. Paired with {@link ServerForgeIngress}, same package, same "one file touches
 * this Forge/engine capability" convention.
 *
 * <p>
 * Installed once per server foundation, from {@code ServerFoundationBooter#installFoundation()}.
 */
// see RM_SAT_022
@PlatformBound(reason = "egress")
public final class ServerForgeEgress implements ForgeEgress {

    @Override
    public Optional<Entity> getEntity(Level level, UUID uuid) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return Optional.empty();
        }
        return Optional.ofNullable(serverLevel.getEntity(uuid));
    }

    /**
     * Reaches the online-player list directly via {@link ServerLifecycleHooks} rather than through
     * any specific {@link ServerLevel}, since a player's current dimension is exactly the thing a
     * caller resolving fresh every call doesn't have cached anywhere to ask.
     */
    // see SAT_071
    @Override
    public Optional<Player> getPlayer(UUID uuid) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(server.getPlayerList().getPlayer(uuid));
    }

    @Override
    public Iterable<Level> levels() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return List.of();
        }
        List<Level> levels = new ArrayList<>();
        for (ServerLevel level : server.getAllLevels()) {
            levels.add(level);
        }
        return levels;
    }
}
