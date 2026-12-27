package com.arryn.frontiermode.effects.client;

import com.arryn.satchel.common.util.SimParity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

import java.util.UUID;

/**
 * Effects that every client works out for itself, with no packet: each one computes the same yes or no from what it
 * already has synced, a stable id and the world's game time. {@link SimParity#isCheckpoint} says which ticks are
 * eligible, and {@link SimParity#parityRoll} decides on those ticks, so two clients agree because they read the same
 * clock.
 *
 * <p>It works only for an effect whose occurrence is a function of synced inputs. One that depends on something a
 * client isn't told (attunement, team membership) is sent by the server, through {@code EffectsAPI}.
 */
// see wiki frontiermode/architecture/effects § Two dispatch paths, chosen per effect
public final class ClientEffectsAPI {

    private ClientEffectsAPI() {
    }

    /**
     * Spawns one client-local particle if the level's game time is a checkpoint of
     * {@code checkpointInterval} and the roll for {@code sourceId} and {@code salt} comes under
     * {@code probability}. {@code sourceId} must be a stable id already synced to every client
     * watching (a border's, a boss's), since the roll comes from it.
     *
     * @param salt a number of the caller's own (see {@link SimParity#parityValue}), so that two
     *             effects with the same id do not fire together
     */
    public static void spawnParticleOnParity(
            ClientLevel level,
            UUID sourceId,
            long salt,
            long checkpointInterval,
            double probability,
            ParticleOptions particle,
            double x, double y, double z,
            double xSpeed, double ySpeed, double zSpeed
    ) {
        long gameTime = level.getGameTime();
        if (!SimParity.isCheckpoint(gameTime, checkpointInterval)) {
            return;
        }
        if (SimParity.parityRoll(sourceId, gameTime, salt) >= probability) {
            return;
        }
        level.addParticle(particle, x, y, z, xSpeed, ySpeed, zSpeed);
    }

    /** Plays one client-local sound, by the same test as {@link #spawnParticleOnParity}. */
    public static void playSoundOnParity(
            ClientLevel level,
            UUID sourceId,
            long salt,
            long checkpointInterval,
            double probability,
            SoundEvent sound,
            SoundSource category,
            double x, double y, double z,
            float volume, float pitch
    ) {
        long gameTime = level.getGameTime();
        if (!SimParity.isCheckpoint(gameTime, checkpointInterval)) {
            return;
        }
        if (SimParity.parityRoll(sourceId, gameTime, salt) >= probability) {
            return;
        }
        level.playLocalSound(x, y, z, sound, category, volume, pitch, false);
    }

    /**
     * Spawns one client-local particle that lives {@code lifetimeTicks} ticks, not the particle's own default, and
     * stays exactly where it is put: its speed is zeroed, which removes the small random drift every particle starts
     * with. A particle with gravity still falls, so pass one without, such as the shared amethyst particle. There is no
     * roll here: the caller decides. Nothing happens if the particle engine declines to create it.
     */
    public static void spawnParticleWithLifetime(
            ClientLevel level,
            ParticleOptions particle,
            double x, double y, double z,
            int lifetimeTicks
    ) {
        Particle created = Minecraft.getInstance().particleEngine.createParticle(particle, x, y, z, 0.0, 0.0, 0.0);
        if (created != null) {
            created.setLifetime(lifetimeTicks);
            created.setParticleSpeed(0.0, 0.0, 0.0);
        }
    }
}
