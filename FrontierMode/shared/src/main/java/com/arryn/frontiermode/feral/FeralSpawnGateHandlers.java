package com.arryn.frontiermode.feral;

import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.core.server.MobSpawns;
import com.arryn.frontiermode.feral.common.FeralRules;
import com.arryn.frontiermode.feral.server.FeralPresence;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Optional;

/**
 * Feral's two natural-spawn gates: hostiles in the Wilds spawn regardless of light level. Vanilla
 * refuses a bright spawn at two separate points -- the placement check before the mob exists, and
 * the position check after it is created and placed -- and both apply a light test to a
 * {@code Monster}, so both are lifted. See feral.md § How Feral hooks the game; the same two-gate
 * shape as sentinels in daylight ({@code SentinelJigHandlers}).
 *
 * <p>The consumers of {@link WildsPlacementCheck} and {@link WildsPositionCheck}. The ingress's
 * resolvers have already bounced every firing outside the Wilds and every non-hostile type, so a consumer
 * only decides.
 */
final class FeralSpawnGateHandlers {

    private FeralSpawnGateHandlers() {
    }

    /**
     * Gate 1, placement. The event is only built for a {@code MobCategory.MONSTER} type at a position in
     * the Wilds.
     *
     * <ul>
     *   <li><b>Peaceful:</b> {@link MobSpawns#refuses} says no, so the result stays unset and vanilla refuses.
     *   <li><b>Not a natural spawn</b> (a monster spawner block, a trial spawner): the player rules are skipped
     *       and it goes straight to the surface re-check and {@code allow()}.
     *   <li><b>The nearest player is in the Wilds too:</b> {@code deny()} -- around a player out
     *       there, the pack is the population, not natural spawns.
     *   <li><b>The spot is beyond {@link FeralRules#ambientDespawnRadius()} of the nearest player, or that player
     *       already has {@link FeralRules#ambientFeralCap()} ambient Feral within it:</b> {@code deny()}, so the
     *       Wilds side cannot fill vanilla's one hostile cap (feral.md § Ambient Feral are capped). Neither logs
     *       per call; the live count line carries their tallies.
     *   <li><b>Otherwise</b> (or no player is found): {@code allow()}, so the Wilds reads as dangerous from
     *       inside the Frontier. {@code allow()} bypasses vanilla's whole monster predicate, not just its
     *       darkness test, so the spawn surface is re-checked first; if it fails, the result stays unset and
     *       vanilla refuses.
     * </ul>
     */
    static void onPlacementCheck(WildsPlacementCheck event) {
        Level level = event.level();
        BlockPos pos = event.pos();
        // On Peaceful the result stays unset, so vanilla's own rules refuse the hostile.
        if (MobSpawns.refuses(level, event.entityType())) {
            return;
        }

        if (event.spawnType() == MobSpawnType.NATURAL) {
            Player nearest = level.getNearestPlayer(pos.getX(), pos.getY(), pos.getZ(), -1.0, false);
            if (nearest != null) {
                if (BorderAPI.frontierDistanceAt(level, nearest.blockPosition()) > 0) {
                    event.deny();
                    OUT.debug("[Feral] placement gate denied " + EntityType.getKey(event.entityType()) + " at "
                            + pos.toShortString() + ": a player is out in the Wilds");
                    return;
                }
                if (denyAmbient(level, nearest, pos)) {
                    event.deny();
                    return;
                }
            }
        }

        @SuppressWarnings("unchecked")
        EntityType<? extends Mob> mobType = (EntityType<? extends Mob>) event.entityType();
        if (MobSpawns.surfaceAllows(level, mobType, event.spawnType(), pos)) {
            event.allow();
            OUT.debug("[Feral] placement gate allowed " + EntityType.getKey(mobType) + " at " + pos.toShortString());
        }
    }

    // The two ambient denials, tallied for the live count line: the spot is farther from the player than the ambient
    // despawn radius (the same distance, so it would be discarded at once), or the player is at the cap.
    private static boolean denyAmbient(Level level, Player nearest, BlockPos pos) {
        Optional<FeralPresence> presence = FeralPresence.of(level);
        if (presence.isEmpty()) {
            return false;
        }
        double radius = FeralRules.ambientDespawnRadius();
        if (nearest.distanceToSqr(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5) > radius * radius) {
            presence.get().tallyDeniedFar();
            return true;
        }
        if (presence.get().ambientNear(nearest, radius) >= FeralRules.ambientFeralCap()) {
            presence.get().tallyAtCap();
            return true;
        }
        return false;
    }

    /**
     * Gate 2, position. After the mob is created and placed, vanilla checks
     * {@code checkSpawnRules} (a light test for every {@code Monster}) and
     * {@code checkSpawnObstruction}. The event is only built for a {@code MobCategory.MONSTER} standing in
     * the Wilds -- for a natural spawn, one gate 1 allowed -- and it is allowed if nothing is in its way;
     * {@code allow()} bypasses the obstruction test too, so it's re-checked here. On Peaceful ({@link
     * MobSpawns#refuses}) the result stays unset and vanilla refuses.
     */
    static void onPositionCheck(WildsPositionCheck event) {
        Mob mob = event.mob();
        // On Peaceful the result stays unset, so vanilla's own rules refuse the hostile.
        if (MobSpawns.refuses(event.level(), mob.getType())) {
            return;
        }
        if (MobSpawns.obstructionClear(event.level(), mob)) {
            event.allow();
            OUT.debug("[Feral] position gate allowed " + EntityType.getKey(mob.getType()) + " at "
                    + mob.blockPosition().toShortString());
        }
    }
}
