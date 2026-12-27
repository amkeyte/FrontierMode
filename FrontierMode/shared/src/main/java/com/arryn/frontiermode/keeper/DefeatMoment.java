package com.arryn.frontiermode.keeper;

import com.arryn.frontiermode.FrontierRegisters;
import com.arryn.frontiermode.effects.server.EffectsAPI;
import com.arryn.frontiermode.keeper.common.BodySurface;
import com.arryn.frontiermode.keeper.common.ChimeQueue;
import com.arryn.satchel.common.tunable.Tunable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * The moment a Keeper falls: an amethyst shatter of thrown shards, sparkle and a pale glow where the body stood, two
 * vanilla break sounds, and three pings of the Cairn's chime that follow. {@code KeeperKind.onDefeat} calls
 * {@link DefeatMoment#play} when a player is credited, in the same tick as the loot and the defeat line. It is for show
 * only: nothing here damages, pushes, burns or breaks, and no entity is spawned.
 *
 * <p>It is server-broadcast through {@link EffectsAPI}, since the fall is a server event no client could derive. The
 * numbers are named constants of this class, set by eye, and nothing is synced. The one {@code Tunable} is
 * {@link DefeatMoment#fallChimeGain}.
 */
// see wiki frontiermode/architecture/keeper/defeat § The fall: burst and chime
public final class DefeatMoment {

    /** A burst is sized by at least this surface, about a Zombie's, so a small body's burst is a Zombie's. */
    static final double MIN_SURFACE = 6.0;
    /** No half size of the burst's box is under this, in blocks. */
    static final double MIN_HALF = 0.5;
    /**
     * A particle sent with a count takes its offset as the standard deviation of a random scatter, not as an extent, so a
     * scatter is {@code half x SCATTER}: about 95% of the particles fall inside the box.
     */
    static final double SCATTER = 0.5;

    static final double SHARD_DENSITY = 3.0;
    static final int SHARD_MAX = 48;
    static final double SPARKLE_DENSITY = 4.0;
    static final int SPARKLE_MAX = 240;
    static final double FLASH_DENSITY = 1.0;
    static final int FLASH_MAX = 60;

    /** How fast the pale glow is thrown outward from the center. */
    static final double FLASH_SPEED = 0.12;
    /** A shard's horizontal speed, away from the center, times a random 0.5 to 1.0. */
    static final double SHARD_OUT = 0.2;
    /** A shard's upward speed, times a random 0.5 to 1.0. */
    static final double SHARD_LIFT = 0.35;

    /** The block-break shatter's pitch. Neither shatter is pitched below 0.8, so nothing low sounds at the fall. */
    static final float BLOCK_PITCH = 0.85f;

    /** Ticks from the burst to the first ping. */
    static final int CHIME_FIRST = 15;
    /** Ticks between the pings. */
    static final int CHIME_SPACING = 14;
    static final int CHIME_PINGS = 3;
    static final float CHIME_PITCH = 1.0f;

    private DefeatMoment() {
    }

    /**
     * Gain of the Cairn's ping played as the chime at a Keeper's fall: multiplies a volume of 1.0. Read where the ping
     * is played, each time.
     */
    // see wiki frontiermode/architecture/effects § Sound gain
    public static float fallChimeGain() {
        return new Tunable("fallChimeGain", 0f, 4f, 1.0f).floatValue();
    }

    /**
     * Plays the burst and the shatter at the middle of {@code body}'s box, or at {@code where} when no body is held, and
     * queues the three pings on the Keeper fixture when there is one. The box is the body's own at death, so its hitbox
     * scale is already in it.
     */
    public static void play(Level level, BlockPos where, Optional<Mob> body) {
        AABB box = body.map(Mob::getBoundingBox).orElse(null);
        Vec3 center = box != null ? box.getCenter() : Vec3.atCenterOf(where);
        double surface = box != null ? BodySurface.of(box) : 0.0;
        double halfX = half(box != null ? box.getXsize() : 0.0);
        double halfY = half(box != null ? box.getYsize() : 0.0);
        double halfZ = half(box != null ? box.getZsize() : 0.0);
        RandomSource random = level.getRandom();

        shards(level, random, center, halfX, halfY, halfZ, count(SHARD_DENSITY, SHARD_MAX, surface));

        EffectsAPI.broadcastParticle(level, FrontierRegisters.AMETHYST_PARTICLE.get(), center.x, center.y, center.z,
                count(SPARKLE_DENSITY, SPARKLE_MAX, surface), halfX * SCATTER, halfY * SCATTER, halfZ * SCATTER, 0.0);

        EffectsAPI.broadcastParticle(level, ParticleTypes.END_ROD, center.x, center.y, center.z,
                count(FLASH_DENSITY, FLASH_MAX, surface),
                halfX * SCATTER * 0.1, halfY * SCATTER * 0.1, halfZ * SCATTER * 0.1, FLASH_SPEED);

        // Vanilla's sounds, so they have no gain row.
        EffectsAPI.broadcastSound(level, center.x, center.y, center.z,
                SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 1.0f, 1.0f);
        EffectsAPI.broadcastSound(level, center.x, center.y, center.z,
                SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.BLOCKS, 1.0f, BLOCK_PITCH);

        // The pings are queued only with a Keeper fixture to hold them. Without one the cascade has already warned that
        // the Keeper data is not available, the pings are skipped and the burst has still played.
        KeeperAPI.keepers(level).ifPresent(keepers -> {
            for (int i = 0; i < CHIME_PINGS; i++) {
                keepers.queueChime(center.x, center.y, center.z,
                        level.getGameTime() + CHIME_FIRST + (long) i * CHIME_SPACING);
            }
        });
    }

    /** Plays one ping of the chime: the Cairn's ping at 1.0 times {@link DefeatMoment#fallChimeGain}. */
    static void playPing(Level level, ChimeQueue.Ping ping) {
        EffectsAPI.broadcastSound(level, ping.x(), ping.y(), ping.z(), FrontierRegisters.CAIRN_PING.get(),
                SoundSource.BLOCKS, 1.0f * fallChimeGain(), CHIME_PITCH);
    }

    /**
     * How many particles a layer sends: {@code min(max, ceil(density x surface))}, the surface being at least
     * {@link DefeatMoment#MIN_SURFACE}.
     */
    public static int count(double density, int max, double surface) {
        return Math.min(max, (int) Math.ceil(density * Math.max(surface, MIN_SURFACE)));
    }

    /** Half the size of the box along an axis, and never under {@link DefeatMoment#MIN_HALF}. */
    public static double half(double size) {
        return Math.max(MIN_HALF, size / 2.0);
    }

    /**
     * The shards are thrown, one packet each, because a counted send cannot throw anything upward: sent with a count the
     * game gives every particle a random velocity on each axis, centered on zero. Sent with a count of 0, one particle goes
     * to the exact point with the velocity given. Each starts at a random point in the box, goes away from the center
     * horizontally and up, and falls under gravity.
     */
    private static void shards(Level level, RandomSource random, Vec3 center, double halfX, double halfY, double halfZ,
                               int count) {
        ParticleOptions shard = new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.AMETHYST_SHARD));
        for (int i = 0; i < count; i++) {
            double x = center.x + (random.nextDouble() * 2.0 - 1.0) * halfX;
            double y = center.y + (random.nextDouble() * 2.0 - 1.0) * halfY;
            double z = center.z + (random.nextDouble() * 2.0 - 1.0) * halfZ;

            double awayX = x - center.x;
            double awayZ = z - center.z;
            double length = Math.sqrt(awayX * awayX + awayZ * awayZ);
            if (length < 1.0e-4) {
                // Over the center: any direction will do.
                double angle = random.nextDouble() * 2.0 * Math.PI;
                awayX = Math.cos(angle);
                awayZ = Math.sin(angle);
                length = 1.0;
            }
            double out = SHARD_OUT * (0.5 + 0.5 * random.nextDouble()) / length;
            double lift = SHARD_LIFT * (0.5 + 0.5 * random.nextDouble());

            EffectsAPI.broadcastParticle(level, shard, x, y, z, 0, awayX * out, lift, awayZ * out, 1.0);
        }
    }
}
