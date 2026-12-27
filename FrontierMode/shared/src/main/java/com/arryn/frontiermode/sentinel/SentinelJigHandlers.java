package com.arryn.frontiermode.sentinel;

import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.core.server.MobSpawns;
import com.arryn.frontiermode.sentinel.common.SentinelRules;
import com.arryn.frontiermode.sentinel.goals.SentinelAllyTargetGoal;
import com.arryn.frontiermode.sentinel.server.SentinelPresence;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;

/**
 * The bodies of the consumers that {@link SentinelConsumers} declares for four of the module's events: the join that
 * queues a Sentinel in presence, the two daylight gates, and the conversion that is cancelled. Which firings reach them
 * is each event's own {@code passes}. Conversion at a spawn is {@link SentinelPresence#onMobSpawnFinalize}.
 */
final class SentinelJigHandlers {

    private SentinelJigHandlers() {
    }

    /**
     * A mob that carries the Sentinel record has joined the level, fresh or loaded from disk. It gets its
     * ally goal back (goals aren't saved, and the call is idempotent) and is queued in presence; the
     * Trinket's tick adopts it, or dismisses it when its boss is defeated or unknown.
     */
    static void onSentinelJoining(SentinelJoining joining) {
        Mob mob = joining.mob();
        SentinelAllyTargetGoal.addTo(mob);
        SentinelPresence.of(joining.level()).ifPresent(presence -> presence.join(mob, !joining.loadedFromDisk()));
    }

    /**
     * A live Sentinel never converts: a conversion would copy the record to the new mob only after that
     * mob has joined the level, so the converted mob would be a Sentinel on the server with no size, no
     * trail and no entry in the synced fixture. Cancelling keeps the Sentinel whole.
     */
    static void onSentinelConverting(SentinelConverting converting) {
        converting.cancel();
    }

    /**
     * The placement gate, the first of the two that a natural spawn passes ({@link #onSpawnPositionCheck} is the
     * second). Inside a boss's Sentinel placement radius, and only there, the darkness test is lifted for a spawn that
     * will become a Sentinel. The placement roll that conversion uses runs here, before the mob exists: on a hit the
     * spawn is allowed and its position recorded, so that conversion skips its own roll. It acts inside the Frontier
     * only, since the Wilds' gate is Feral's, and leaves alone the types that can't be Sentinels
     * ({@link SentinelConversion#canBeSentinel}).
     */
    // see wiki frontiermode/architecture/sentinels/behavior § Sentinels in daylight
    static void onSpawnPlacementCheck(SentinelPlacementCheck check) {
        EntityType<?> type = check.entityType();
        Level level = check.level();
        BlockPos pos = check.pos();
        if (BorderAPI.frontierDistanceAt(level, pos) > 0) {
            return;
        }
        SentinelPresence.of(level).ifPresent(presence -> {
            if (!SentinelConversion.canBeSentinel(type) || !presence.rollPlacementAt(level, pos)) {
                return;
            }
            // allow() bypasses all of Monster.checkMonsterSpawnRules, not just its darkness test, so
            // the one other rule, a valid block to stand on, is asked again here.
            @SuppressWarnings("unchecked")
            EntityType<? extends Mob> mobType = (EntityType<? extends Mob>) type;
            if (MobSpawns.surfaceAllows(level, mobType, check.spawnType(), pos)) {
                check.allow();
                presence.markLifted(pos);
            }
        });
    }

    /**
     * The position gate, the second that a natural spawn passes: once the mob is made and placed, vanilla asks
     * {@code checkSpawnRules} (a light test for a {@code Monster}) and {@code checkSpawnObstruction}. A mob standing on
     * a lifted position is allowed if nothing is in its way: {@code allow()} skips the obstruction test too, so that is
     * asked again here. It reads the lifted position and leaves it in place for finalize-spawn to consume.
     */
    // see wiki frontiermode/architecture/sentinels/behavior § Sentinels in daylight
    static void onSpawnPositionCheck(SentinelPositionCheck check) {
        Level level = check.level();
        Mob mob = check.mob();
        SentinelPresence.of(level).ifPresent(presence -> {
            if (presence.isLifted(mob.blockPosition()) && MobSpawns.obstructionClear(level, mob)) {
                check.allow();
            }
        });
    }
}
