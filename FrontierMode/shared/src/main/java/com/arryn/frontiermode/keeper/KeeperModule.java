package com.arryn.frontiermode.keeper;

import com.arryn.frontiermode.border.common.TargetResolverRegistry;
import com.arryn.frontiermode.border.common.TargetType;
import com.arryn.frontiermode.boss.BossAPI;
import com.arryn.frontiermode.boss.BossPositionListeners;
import com.arryn.frontiermode.boss.common.BossKinds;
import com.arryn.frontiermode.boss.common.fixture.BossRecord;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.config.JigPolicies;
import com.arryn.satchel.common.util.out.OUT;

/**
 * Entry point for the Keeper module: the Boss base's first kind. Depends on Boss and Border, so it initializes
 * after {@code BorderModule.init()} and {@code BossModule.init()}. It registers the jig, the kind, the
 * arrival's listener, and the resolver Border's navigator asks where a boss is.
 */
// see wiki frontiermode/architecture/keeper
public final class KeeperModule {

    private KeeperModule() {
    }

    public static void init() {
        OUT.info("[Keeper] init(): Module initiating.");
        Satchel.registerJig(JigPolicies.SideApplicability.BOTH, () -> KeeperJigConfig.build());
        BossKinds.register(new KeeperKind());
        BossPositionListeners.register(KeeperPositionListener::onBossPositioned);
        registerNavigatorResolver();
    }

    // Where a boss is, for Border's navigator.
    private static void registerNavigatorResolver() {
        TargetResolverRegistry.register(TargetType.BOSS, (level, bossId) ->
                BossAPI.bosses(level)
                        .flatMap(fixture -> fixture.CRUD.get(bossId))
                        .map(BossRecord::position));
    }
}
