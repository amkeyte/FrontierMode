package com.arryn.frontiermode.coordination.server;

import com.arryn.frontiermode.border.server.SickWildlife;
import com.arryn.frontiermode.coordination.MobSpawnFinalizing;
import com.arryn.frontiermode.coordination.SpawnIngress;
import com.arryn.frontiermode.feral.server.FeralAPI;
import com.arryn.frontiermode.sentinel.server.SentinelPresence;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.config.JigPolicies;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;

/**
 * The one consumer of {@link MobSpawnFinalizing}, and the one place that states the order in which modules get their
 * turn at a spawn: Feral's refusal of a Slime or Magma Cube in the Wilds, then the Sentinel conversion, then Border's
 * Sick Wildlife roll, then Feral's density roll. It depends on all three modules and none of them depends on it, so it
 * is in none of them. What each module decides stays inside that module.
 *
 * <p>The module keeps no state. Its ingress, {@link SpawnIngress}, is on the server side only.
 */
// see wiki frontiermode/architecture/sentinels/conversion § Hooking the spawn event,
//     wiki frontiermode/architecture/coordination § The fan-out
public final class SpawnCoordinator {

    private SpawnCoordinator() {
    }

    public static void init() {
    }

    /**
     * Gives each module its turn. When Feral refuses the spawn it is denied and nobody else gets a
     * turn.
     */
    public static void onFinalizing(MobSpawnFinalizing spawn) {
        // The event is server-only by construction; the check spares a raw cast.
        //noinspection resource
        if (!(spawn.level() instanceof ServerLevel level)) {
            return;
        }
        Mob mob = spawn.mob();


        if (FeralAPI.shouldDenySpawn(mob, level)) {
            spawn.denySpawn();
            return;
        }

        SentinelPresence.finalizing(mob, level);
        SickWildlife.onMobSpawnFinalize(mob, level);
        FeralAPI.onMobSpawnFinalize(mob, level);
    }
}
