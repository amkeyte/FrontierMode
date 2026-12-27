package com.arryn.frontiermode.bosstell;

import com.arryn.frontiermode.FrontierKeys;
import com.arryn.frontiermode.bosstell.common.bundle.LastGatewayBundle;
import com.arryn.frontiermode.bosstell.common.bundle.TellBundle;
import com.arryn.frontiermode.bosstell.common.fixture.BossTellFixture;
import com.arryn.frontiermode.bosstell.common.fixture.LastGatewayFixture;
import com.arryn.satchel.common.jig.config.JigBundles;
import com.arryn.satchel.common.jig.config.JigPolicies;
import com.arryn.satchel.common.jig.level.LevelJigConfig;
import com.arryn.satchel.common.jig.level.LevelScope;
import com.arryn.satchel.common.lifecycle.EventHandlers;
import com.arryn.satchel.common.lifecycle.ScopeEvent;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Builds {@code TELL_JIG}: a {@code SERVER}-only {@code LevelJigConfig} holding {@link BossTellFixture} in
 * {@link TellBundle}, and the compass's {@link LastGatewayFixture} in {@link LastGatewayBundle}. The client does
 * nothing with either (tells are broadcast sound and particles), so there is no networking. It ticks, with the
 * execution pulse on, and the tell fixture's tick is the tell pass. The bundles are created when the jig's scope loads,
 * because a bundle exists only once something creates it and nothing else creates these.
 *
 * <p>The jig allows persistence for {@link LastGatewayBundle}, which is saved. {@link TellBundle} is not: its fixture
 * keeps nothing durable. Its cadence counter, RNG and per-boss sound rotation are transient, and the Border's
 * {@code "tell"} curve is Border's own record, so a persisted bundle would write an empty file per level. Registered from
 * {@code BossTellModule.init()} as a {@code SERVER} factory.
 */
// see wiki frontiermode/architecture/discovery-systems § Environmental Tells,
//     wiki frontiermode/architecture/special-compass § Enchanted in the End
final class TellJigConfig {

    private TellJigConfig() {
    }

    static LevelJigConfig build() {
        var tellFixture =
                new JigBundles.FixtureDecl<>(
                        FrontierKeys.BOSS_TELL,
                        BossTellFixture::new,
                        JigPolicies.CreatePolicy.ALWAYS
                );
        var tellBundle =
                new JigBundles.BundleDecl<>(
                        FrontierKeys.TELL_BUNDLE,
                        (LevelScope scope) -> new TellBundle(scope, FrontierKeys.TELL_BUNDLE),
                        List.of(tellFixture)
                );
        var lastGatewayFixture =
                new JigBundles.FixtureDecl<>(
                        FrontierKeys.LAST_GATEWAY,
                        LastGatewayFixture::new,
                        JigPolicies.CreatePolicy.ALWAYS
                );
        var lastGatewayBundle =
                new JigBundles.BundleDecl<>(
                        FrontierKeys.LAST_GATEWAY_BUNDLE,
                        (LevelScope scope) -> new LastGatewayBundle(scope, FrontierKeys.LAST_GATEWAY_BUNDLE),
                        List.of(lastGatewayFixture)
                );

        // The per-side bus fires Loaded for every jig's scope, so the handler filters by jig.
        EventHandlers eventHandlers =
                EventHandlers.builder()
                        .on(ScopeEvent.Loaded.class, TellJigConfig::onScopeLoaded)
                        .build();

        LevelJigConfig config = new LevelJigConfig(FrontierKeys.TELL_JIG);
        config.bundles().schema(new JigBundles.Schema<>(List.of(tellBundle, lastGatewayBundle)));
        config.policies().capabilities(new JigPolicies.Capabilities(true, false, false));
        config.policies().persistence(
                new JigPolicies.Persistence(
                        true,
                        JigPolicies.FlushPolicy.EXECUTION_PULSE,
                        JigPolicies.MissingDataPolicy.WARN));
        config.execution()
                .lifecycle(JigPolicies.Lifecycle.defaults().withTick(true).withExecutionPulse(true))
                .eventHandlers(eventHandlers);
        return config;
    }

    /**
     * Creates the Tell bundle when {@code TELL_JIG}'s own scope loads (a module's own {@code Loaded} handler creates
     * its bundles, as {@code ScopeInfo.getOrCreate} documents). Without it the bundle never exists, and the server
     * engine ticks only bundles that exist, so the tell fixture would never run. The gateways' bundle is created in the
     * End alone, so no other level saves an empty one.
     */
    private static void onScopeLoaded(ScopeEvent.Loaded event) {
        if (!event.isJig(FrontierKeys.TELL_JIG)) {
            return;
        }
        event.info().getOrCreate(FrontierKeys.TELL_BUNDLE);
        if (event.info().level().dimension().equals(Level.END)) {
            event.info().getOrCreate(FrontierKeys.LAST_GATEWAY_BUNDLE);
        }
    }
}
