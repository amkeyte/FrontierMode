package com.arryn.frontiermode.sentinel;

import com.arryn.frontiermode.core.EntityScales;
import com.arryn.frontiermode.sentinel.server.SentinelPresence;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.config.JigPolicies;
import com.arryn.satchel.common.util.out.OUT;

/**
 * Entry point of the Sentinel module: hostile mobs converted at spawn near a Keeper. It depends on Keeper, so it
 * initializes after {@code KeeperModule.init()}, and {@code boss} and {@code keeper} know nothing of it. The module is
 * a root, holding registration lines only.
 *
 * <p>A Sentinel is a record on the mob ({@link SentinelData}). The ones present in the level are
 * {@link SentinelPresence}, a Trinket on {@code SENTINEL_JIG}, which {@code SpawnCoordinator} calls for each spawn, and
 * the synced record that clients read is {@code SentinelFixture} in that jig's bundle. Nothing is saved.
 */
// see wiki frontiermode/architecture/sentinels
public final class SentinelModule {

    private SentinelModule() {
    }

    public static void init() {
        OUT.info("[Sentinel] init(): Module initiating.");
        Satchel.registerJig(JigPolicies.SideApplicability.BOTH, () -> SentinelJigConfig.build());
        EntityScales.register(new SentinelScaleSource());
    }
}
