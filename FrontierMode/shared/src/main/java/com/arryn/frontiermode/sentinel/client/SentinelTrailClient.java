package com.arryn.frontiermode.sentinel.client;

import com.arryn.frontiermode.FrontierRegisters;
import com.arryn.frontiermode.effects.client.ClientEffectsAPI;
import com.arryn.frontiermode.sentinel.common.fixture.SentinelFixture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;

/**
 * What the client does for the Sentinels it knows (sentinels.md § The trail), driven by the client Trinket's tick: the
 * trail. The client hitbox is {@code ScaleRefresh}'s, in {@code core}.
 *
 * <p><b>The trail:</b> a short-lived line of the shared amethyst particle at the feet of every
 * sentinel near the local player, drawn by each client from state it already has. Whether a mob is a
 * sentinel comes from the synced {@link SentinelFixture}, and a tracked mob's position is
 * already known to the client, so no packet is needed. Each drop is {@code trailParticleCount} particles, each at a
 * random spot across the block the sentinel stands in and at a random height from the sentinel's feet up to
 * {@link #TRAIL_HEIGHT} above them, so a moving sentinel leaves a wide line and one standing
 * still fills its block, marked either way. Each particle stays exactly where it
 * is dropped: the shared amethyst particle has no gravity and its speed is zeroed. The particle's size is the shared
 * particle's, not the trail's: it is the Cairn's and the Keeper's flash as well.
 *
 * <p>Short range and short lifetime are design constraints, not tuning accidents: a long-lived trail
 * would become a visible path to the boss. The four numbers are {@code Tunable}s on the server that
 * reach the client through the fixture.
 *
 * <p>Client-only; the Trinket that calls it guards on the client side, so this class never loads on
 * a dedicated server.
 */
public final class SentinelTrailClient {

    /** How far above the sentinel's feet a mark may land, in blocks; each lands at a random height up to this. */
    private static final double TRAIL_HEIGHT = 0.3;

    private SentinelTrailClient() {
    }

    public static void tick(Level level, SentinelFixture fixture) {
        if (!(level instanceof ClientLevel clientLevel)) {
            return;
        }
        drawTrail(clientLevel, fixture);
    }

    private static void drawTrail(ClientLevel level, SentinelFixture fixture) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.level() != level) {
            return;
        }
        int interval = Math.max(1, fixture.trailIntervalTicks());
        if (level.getGameTime() % interval != 0) {
            return;
        }

        int radius = fixture.trailRadius();
        int lifetime = fixture.trailLifetimeTicks();
        int count = fixture.trailParticleCount();
        RandomSource random = level.getRandom();
        double radiusSq = (double) radius * radius;
        for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(radius),
                m -> fixture.isSentinel(m.getUUID()))) {
            if (mob.distanceToSqr(player) <= radiusSq) {
                // Each at a random spot across the block column the sentinel stands in, from its feet up to TRAIL_HEIGHT.
                double blockX = Mth.floor(mob.getX());
                double blockZ = Mth.floor(mob.getZ());
                for (int i = 0; i < count; i++) {
                    ClientEffectsAPI.spawnParticleWithLifetime(
                            level, FrontierRegisters.AMETHYST_PARTICLE.get(),
                            blockX + random.nextDouble(), mob.getY() + random.nextDouble() * TRAIL_HEIGHT,
                            blockZ + random.nextDouble(), lifetime);
                }
            }
        }
    }
}
