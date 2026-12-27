package com.arryn.frontiermode.feral.server;

import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.core.FrontierIds;
import com.arryn.frontiermode.core.server.MobSpawns;
import com.arryn.frontiermode.difficulty.server.DifficultyAPI;
import com.arryn.frontiermode.feral.FeralData;
import com.arryn.frontiermode.feral.FeralTagging;
import com.arryn.frontiermode.feral.common.FeralLogic;
import com.arryn.frontiermode.feral.common.FeralRules;
import com.arryn.satchel.common.util.MobData;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;

import java.util.Collection;
import java.util.Optional;

/**
 * The pack: counting the Feral mobs ahead of a player, choosing a spot in the cone pack members spawn in,
 * sampling a column, spawning a member, and the speed and follow-range boosts that let it catch a
 * sprinter. A helper keeps no field; it takes the level, the player, presence and a random source as
 * arguments. {@link FeralPlayerTick} decides when.
 */
// see wiki frontiermode/architecture/feral/spawning § The pack
final class FeralPackSpawner {

    // A player more than this many blocks below the surface heightmap is underground as far as the pack is concerned.
    // How many columns of the cone are then sampled for an open floor before this pass gives up.
    private static final int UNDERGROUND_DEPTH = 3;
    private static final int PACK_UNDERGROUND_TRIES = 24;

    // The MobData key that owns a pack member's raised follow range: one modifier per key.
    private static final ResourceLocation PACK_FOLLOW_RANGE_KEY =
            FrontierIds.of("feral_pack_follow_range");

    private FeralPackSpawner() {
    }

    /**
     * How many of {@code feral} are inside {@code area} and ahead of the player. Counting ahead only is
     * the point: a pack the player has run past would otherwise keep satisfying the quota and block a
     * fresh one in front.
     */
    static int countAhead(Collection<Mob> feral, AABB area, Vec3 playerPos, float playerYaw) {
        int count = 0;
        for (Mob mob : feral) {
            if (area.intersects(mob.getBoundingBox()) && isAheadOfPlayer(mob, playerPos, playerYaw)) {
                count++;
            }
        }
        return count;
    }

    /**
     * Whether {@code mob} is inside the cone {@link FeralRules#packSpawnConeHalfAngleDegrees()} either
     * side of the player's own yaw. It is the cone that pack members spawn in, so a mob counts only if it
     * is about where a pack would be placed, and not for being anywhere in front.
     *
     * <p>Yaw, not {@code getLookAngle()}: a pure horizontal heading, immune to the pitch-driven shrinking
     * a 3D look vector's {@code x}/{@code z} components would have when the player looks down.
     */
    static boolean isAheadOfPlayer(Mob mob, Vec3 playerPos, float playerYaw) {
        Vec3 toMob = mob.position().subtract(playerPos);
        if (toMob.x == 0.0 && toMob.z == 0.0) {
            return true;
        }

        double toMobAngle = Math.atan2(-toMob.x, toMob.z);
        double yawRad = Math.toRadians(playerYaw);
        double diff = normalizeAngleRad(toMobAngle - yawRad);
        return Math.abs(diff) <= Math.toRadians(FeralRules.packSpawnConeHalfAngleDegrees());
    }

    /** Wraps a radian angle into {@code (-PI, PI]}, so comparing angles across the +/-180 seam works. */
    private static double normalizeAngleRad(double angle) {
        double twoPi = Math.PI * 2.0;
        angle = angle % twoPi;
        if (angle > Math.PI) {
            angle -= twoPi;
        } else if (angle < -Math.PI) {
            angle += twoPi;
        }
        return angle;
    }

    /**
     * Spawns one pack member, always a Zombie, at a column in the cone ahead of the player ({@link #choosePackSpot}). A
     * spot is skipped if it is outside {@code packArea}, the box that the caller counts members in, if it is more than
     * {@link FeralRules#packSpawnMaxHeight()} blocks above or below the player, or if it is inside a border.
     *
     * <p>The setup is {@code DISPATCHED}: the loader's real finalize-spawn event goes out, so every other module still
     * gets its turn at the spawn, and {@link FeralTagging#onHostileJoining} queues the mob in presence as it joins.
     */
    static void spawnMember(Player player, ServerLevel level, AABB packArea, RandomSource random) {
        BlockPos ground = choosePackSpot(player, level, random);
        if (ground == null || !FeralLogic.isInPackArea(packArea, ground)
                || !FeralLogic.isNearInHeight(player.blockPosition(), ground, FeralRules.packSpawnMaxHeight())) {
            return;
        }
        int frontierDistance = BorderAPI.frontierDistanceAt(level, ground);
        if (frontierDistance <= 0) {
            return;
        }

        // The Feral record, with pack: true, is written before the mob joins the level (preSetup), so
        // the join queues it in presence as a pack member from its first tick. A spawn that fails
        // takes the record with the mob.
        Optional<Mob> spawned = MobSpawns.spawn(level, EntityType.ZOMBIE, ground, MobSpawns.Setup.DISPATCHED,
                mob -> FeralData.writeIfAbsent(mob, frontierDistance, true,
                        DifficultyAPI.pathTipPosition(level.getServer())));
        if (spawned.isEmpty()) {
            return;
        }
        Mob mob = spawned.get();

        applyPackSpeedBoost(mob);
        applyPackFollowRange(mob);
    }

    /**
     * Where the next pack member goes: a spot in the cone ahead of the player. On the surface that is the surface
     * heightmap of a random column in the cone. Underground (the player is more than {@value #UNDERGROUND_DEPTH}
     * blocks below the surface) the heightmap would put the pack on the ground above them, out of reach, so the
     * spot is a standable floor near the player's own height instead, found by sampling up to
     * {@value #PACK_UNDERGROUND_TRIES} columns in the cone, and {@code null} if none is open: nothing spawns in
     * rock, and the next pass tries again. A tight tunnel gets fewer members than an open cave.
     *
     * <p>The surface can be far below a player on a cliff or a tower. {@link #spawnMember} skips a spot more than
     * {@link FeralRules#packSpawnMaxHeight()} blocks down, so a player that high has no pack.
     */
    private static BlockPos choosePackSpot(Player player, Level level, RandomSource random) {
        BlockPos playerPos = player.blockPosition();
        int surfaceY = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, playerPos).getY();
        if (playerPos.getY() >= surfaceY - UNDERGROUND_DEPTH) {
            double[] xz = samplePackColumn(player, random);
            return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    BlockPos.containing(xz[0], player.getY(), xz[1]));
        }

        Mob probe = EntityType.ZOMBIE.create(level);
        if (probe == null) {
            return null;
        }
        for (int i = 0; i < PACK_UNDERGROUND_TRIES; i++) {
            double[] xz = samplePackColumn(player, random);
            Optional<BlockPos> spot = MobSpawns.standingSpot(
                    level, probe, 1.0F, (int) Math.floor(xz[0]), playerPos.getY(), (int) Math.floor(xz[1]));
            if (spot.isPresent()) {
                return spot.get();
            }
        }
        return null;
    }

    /** A random column in the cone ahead of {@code player}: a bearing within the cone, at a random distance in range. */
    private static double[] samplePackColumn(Player player, RandomSource random) {
        double halfAngleRad = Math.toRadians(FeralRules.packSpawnConeHalfAngleDegrees());
        double angle = Math.toRadians(player.getYRot()) + (random.nextDouble() * 2.0 - 1.0) * halfAngleRad;
        double distance = FeralRules.packSpawnMinDistance()
                + random.nextDouble() * (FeralRules.packSpawnMaxDistance() - FeralRules.packSpawnMinDistance());
        return new double[]{player.getX() + (-Math.sin(angle)) * distance, player.getZ() + Math.cos(angle) * distance};
    }

    /**
     * Gives a pack member the speed to keep up with a sprinting player, which a plain zombie cannot. The effect's
     * swirling particles are left visible on purpose: they show that this mob is unnaturally fast. It lasts
     * {@link FeralRules#packSpeedDurationTicks()}, and it is the pack's despawn rule ({@code FeralCleanup}) that ends a
     * chase, not the effect running out.
     */
    private static void applyPackSpeedBoost(Mob mob) {
        mob.addEffect(new MobEffectInstance(
                MobEffects.MOVEMENT_SPEED, FeralRules.packSpeedDurationTicks(),
                FeralRules.packSpeedAmplifier(), false, true));
    }

    /**
     * Raises how far a pack member notices a player from to {@link FeralRules#packFollowRange()}. Vanilla's
     * {@code Attributes.FOLLOW_RANGE} for a zombie is shorter than {@link FeralRules#packSpawnMaxDistance()}, so a
     * member made at the far end of the cone would stand there until the player came closer.
     */
    private static void applyPackFollowRange(Mob mob) {
        // A modifier owned by this key, set to a target reach: MobData keeps it across a conversion and
        // never writes the attribute's base.
        MobData.setFollowRange(mob, PACK_FOLLOW_RANGE_KEY, FeralRules.packFollowRange());
    }
}
