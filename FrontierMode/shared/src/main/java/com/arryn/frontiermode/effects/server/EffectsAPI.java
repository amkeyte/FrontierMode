package com.arryn.frontiermode.effects.server;


import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.Objects;

/**
 * Effects the server decides on and sends to players: particles, sounds, lightning for show and boss bars. It is the
 * path for anything random, or that depends on what a client isn't told. An effect every client can work out from
 * synced state is played by {@link com.arryn.frontiermode.effects.client.ClientEffectsAPI}, with no packet.
 *
 * <p><b>One code set on both sides.</b> Each method takes the common type ({@code Level}, {@code Player}) and does its
 * server work only when it is handed the server's: given a client's level or player it does nothing, because the server
 * sends the effect. So a caller carries no {@code ServerLevel} or {@code ServerPlayer}.
 *
 * <p>Callers pass plain parameters (a position, a particle type, a sound event). Nothing here knows what the effect is
 * for.
 */
// see wiki frontiermode/architecture/effects § Two dispatch paths, chosen per effect
public final class EffectsAPI {

    private EffectsAPI() {
    }

    /**
     * Sends a particle that only {@code player} sees. For a {@code Player} that is not the server's it does nothing.
     * The send is not forced ({@code false} for vanilla's "force" flag), so vanilla's own render distance decides
     * whether the client shows it.
     */
    @SuppressWarnings("resource")
    public static void sendParticleToPlayer(
            Player player,
            ParticleOptions particle,
            double x, double y, double z,
            int count,
            double xOffset, double yOffset, double zOffset,
            double speed
    ) {
        if (player instanceof ServerPlayer serverPlayer) {
            //noinspection resource
            serverPlayer.serverLevel().sendParticles(
                    serverPlayer, particle, false, x, y, z, count, xOffset, yOffset, zOffset, speed);
        }
    }

    /** Sends a particle to every player near enough to track it. For a client's level it does nothing. */
    public static void broadcastParticle(
            Level level,
            ParticleOptions particle,
            double x, double y, double z,
            int count,
            double xOffset, double yOffset, double zOffset,
            double speed
    ) {
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(particle, x, y, z, count, xOffset, yOffset, zOffset, speed);
        }
    }

    /** Plays a sound to every player within vanilla's hearing range of it. For a client's level nobody hears it. */
    public static void broadcastSound(
            Level level,
            double x, double y, double z,
            SoundEvent sound,
            SoundSource category,
            float volume,
            float pitch
    ) {
        level.playSound(null, x, y, z, sound, category, volume, pitch);
    }

    /**
     * Plays a sound that only {@code player} hears, by sending the packet straight to their connection.
     * {@code Level.playSound}'s {@code Player} parameter cannot do this: it names the one player to leave out. For a
     * {@code Player} that is not the server's it does nothing.
     */
    public static void sendSoundToPlayer(
            Player player,
            SoundEvent sound,
            SoundSource category,
            double x, double y, double z,
            float volume,
            float pitch
    ) {
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.connection.send(new ClientboundSoundPacket(
                    Holder.direct(sound), category, x, y, z, volume, pitch, serverPlayer.getRandom().nextLong()));
        }
    }

    /**
     * Strikes vanilla's lightning at the bottom center of {@code pos}, for show: flash and thunder, no fire, no damage
     * and no mob changed. It does nothing where entities do not tick: a bolt ends itself on its own tick, so there it
     * would stay, and strike again for each player who came into view of it. For a client's level it does nothing.
     */
    // see wiki frontiermode/architecture/effects § Harmless lightning
    public static void showLightning(Level level, BlockPos pos) {
        if (level instanceof ServerLevel serverLevel && serverLevel.isPositionEntityTicking(pos)) {
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(serverLevel);
            // Null only for an entity type a feature flag has turned off, and lightning has none.
            Objects.requireNonNull(bolt, "bolt");
            bolt.moveTo(Vec3.atBottomCenterOf(pos));
            bolt.setVisualOnly(true);
            serverLevel.addFreshEntity(bolt);
        }
    }

    /**
     * A new boss bar with no viewers. It is state the server holds, so no client can work it out for
     * itself. Callers add and remove players and set progress on the returned handle, and must
     * {@link BossBarHandle#removeAll()} when they're done with it: a bar nobody removes stays on its
     * viewers' screens.
     */
    // see wiki frontiermode/architecture/effects § Boss bars (persistent visual state)
    public static BossBarHandle createBossBar(
            Component title, BossEvent.BossBarColor color, BossEvent.BossBarOverlay overlay) {
        return new BossBarHandle(new ServerBossEvent(title, color, overlay));
    }
}
