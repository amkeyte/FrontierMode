package com.arryn.frontiermode.feral.server;

import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.feral.FeralTagging;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.level.Level;

/**
 * The feral module's public surface: the two calls that {@code SpawnCoordinator} makes for a spawn. It asks
 * {@link #shouldDenySpawn} before any module gets its turn and calls {@link #onMobSpawnFinalize} last of all.
 */
// see wiki frontiermode/architecture/feral/code-map § Class map
public final class FeralAPI {

    private FeralAPI() {
    }

    /**
     * Whether Feral refuses this spawn: a Slime or a Magma Cube (which is a {@code Slime}) in the Wilds. Inside the
     * border they spawn as they do in vanilla. The caller refuses with {@code MobSpawnFinalizing#denySpawn()} and not
     * by cancelling, which only skips {@code Mob#finalizeSpawn}'s setup and lets the mob spawn all the same.
     */
    public static boolean shouldDenySpawn(Mob mob, Level level) {
        return mob instanceof Slime && BorderAPI.frontierDistanceAt(level, mob.blockPosition()) > 0;
    }

    /**
     * The density roll. It tags nothing ({@link FeralTagging#onHostileJoining} does) and never cancels the spawn, and
     * while the density mechanic is switched off ({@link FeralDensity}) it does nothing.
     */
    public static void onMobSpawnFinalize(Mob mob, ServerLevel level) {
        FeralDensity.rollOnSpawn(mob, level);
    }
}
