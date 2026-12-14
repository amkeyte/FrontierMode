package com.arryn.frontiermode.border.common.bundle;

import com.arryn.frontiermode.FrontierKeys;
import com.arryn.frontiermode.border.common.fixture.BordersFixture;
import com.arryn.frontiermode.border.common.fixture.BorderCurveFixture;
import com.arryn.frontiermode.border.common.fixture.BorderPregenFixture;
import com.arryn.frontiermode.border.common.fixture.WildsLoopMixFixture;
import com.arryn.satchel.common.bundle.Capability;
import com.arryn.satchel.common.bundle.SatchelBundle;
import com.arryn.satchel.common.identity.BundleKey;
import com.arryn.satchel.common.jig.guts.SatchelScope;

import java.util.Optional;

/**
 * World-scoped bundle hosting {@link BordersFixture} and its sibling fixtures ({@link BorderCurveFixture},
 * {@link BorderPregenFixture}) -- see {@code BorderJig.build()} for the schema wiring.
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
     * Border state must survive a restart (see BorderJig's LevelJigConfig --
     * capabilities/persistence policy declared there), so this bundle declares the matching
     * requirement itself; the engine now gates promotion on this, not on the jig-level policy
     * alone. NETWORKING added: without it the client-side bundle never receives a
     * parcel and stays stuck CREATED, so the client holds no Borders.
     */
    @Override
    public int required() {
        return Capability.PERSISTENCE.bit() | Capability.NETWORKING.bit();
    }

    public Optional<BorderCurveFixture> curve() {
        return get(FrontierKeys.CURVE);
    }

    public Optional<BorderPregenFixture> pregen() {
        return get(FrontierKeys.PREGEN);
    }

    public Optional<WildsLoopMixFixture> loopMix() {
        return get(FrontierKeys.LOOP_MIX);
    }
}
