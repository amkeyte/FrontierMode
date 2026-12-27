package com.arryn.frontiermode.boss;

import com.arryn.frontiermode.FrontierKeys;
import com.arryn.frontiermode.boss.common.bundle.BossBundle;
import com.arryn.frontiermode.boss.common.fixture.BossFixture;
import com.arryn.satchel.common.jig.config.JigBundles;
import com.arryn.satchel.common.jig.config.JigPolicies;
import com.arryn.satchel.common.jig.level.LevelJigConfig;
import com.arryn.satchel.common.jig.level.LevelScope;
import com.arryn.satchel.common.lifecycle.EventHandlers;
import com.arryn.satchel.common.lifecycle.ScopeEvent;
import com.arryn.satchel.common.trinket.DynamicTrinket;
import com.arryn.satchel.common.trinket.Order;

import java.util.List;

/**
 * Builds {@code BOSS_JIG}: a {@code LevelJigConfig} holding the base records in {@link BossBundle}, persisted and
 * networked, with the roster and the record-abilities Trinket. Registered as a {@code BOTH} factory from
 * {@code BossModule.init()}, so each side builds its own config and the registration supplies the side.
 */
// see wiki frontiermode/architecture/boss/code-map § Module wiring
final class BossJigConfig {

    private BossJigConfig() {
    }

    static LevelJigConfig build() {
        var bossFixture =
                new JigBundles.FixtureDecl<>(
                        FrontierKeys.BOSS,
                        BossFixture::new,
                        JigPolicies.CreatePolicy.ALWAYS
                );
        var bossBundle =
                new JigBundles.BundleDecl<>(
                        FrontierKeys.BOSS_BUNDLE,
                        (LevelScope scope) -> new BossBundle(scope, FrontierKeys.BOSS_BUNDLE),
                        List.of(bossFixture)
                );

        EventHandlers eventHandlers =
                EventHandlers.builder()
                        // The client's roster cache holds the last level, so it is dropped when that level's scope
                        // unloads. The bus fires this for every scope of the side.
                        .on(ScopeEvent.Unloaded.class, BossMarkers::onScopeUnloaded)
                        .build();

        LevelJigConfig config = new LevelJigConfig(FrontierKeys.BOSS_JIG);
        config.bundles().schema(new JigBundles.Schema<>(List.of(bossBundle)));
        // Persistent, and networked so that a client runs the same code over the records. Networking is declared twice
        // and both are needed: the second flag here, and BossBundle.required().
        config.policies().capabilities(new JigPolicies.Capabilities(true, true, false));
        config.policies().persistence(
                new JigPolicies.Persistence(
                        true,
                        JigPolicies.FlushPolicy.EXECUTION_PULSE,
                        JigPolicies.MissingDataPolicy.WARN));
        // The execution pulse is needed along with the tick: the persistence flush runs only from onExecutionPulse.
        config.execution()
                .lifecycle(JigPolicies.Lifecycle.defaults().withTick(true).withExecutionPulse(true))
                .eventHandlers(eventHandlers);
        // The roster ticks before the mob abilities (Module Graph § Trinket tick order).
        config.trinkets().declare(BossRoster.class, BossRoster::new).order(Order.NORMAL - 10);
        // The record host, then the record-abilities Trinket that the roster hands each Boss (boss.md § Abilities).
        config.trinkets().declare(DynamicTrinket.class, DynamicTrinket::new);
        config.trinkets().declare(RecordAbilities.class, RecordAbilities::new);

        return config;
    }
}
