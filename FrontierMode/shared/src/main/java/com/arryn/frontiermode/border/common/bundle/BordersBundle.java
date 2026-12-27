package com.arryn.frontiermode.border.common.bundle;

import com.arryn.frontiermode.FrontierKeys;
import com.arryn.frontiermode.border.common.fixture.BordersFixture;
import com.arryn.frontiermode.border.common.fixture.BorderCurveFixture;
import com.arryn.frontiermode.border.common.fixture.WildsLoopMixFixture;
import com.arryn.satchel.common.bundle.Capability;
import com.arryn.satchel.common.bundle.SatchelBundle;
import com.arryn.satchel.common.identity.BundleKey;
import com.arryn.satchel.common.jig.guts.SatchelScope;

import java.util.Optional;

/**
 * The level-scoped bundle of {@link BordersFixture} and its sibling fixtures, {@link BorderCurveFixture}
 * and {@link WildsLoopMixFixture}. {@code BorderJig.build()} declares them.
 *
 * <p>This bundle is intentionally boring: no logic, no state beyond fixtures.
 */
public final class BordersBundle extends SatchelBundle {

    public BordersBundle(
            SatchelScope scope,
            BundleKey<BordersBundle> key
    ) {
        super(scope, key);
    }

    /**
     * Persistence and networking, declared here as well as in {@code BorderJig}'s config, because the engine reads the
     * requirement from the bundle. Without the networking bit the client's bundle never receives a parcel, stays
     * {@code CREATED}, and the client holds no Borders.
     */
    @Override
    public int required() {
        return Capability.PERSISTENCE.bit() | Capability.NETWORKING.bit();
    }

    public Optional<BorderCurveFixture> curve() {
        return get(FrontierKeys.CURVE);
    }

    public Optional<WildsLoopMixFixture> loopMix() {
        return get(FrontierKeys.LOOP_MIX);
    }
}
