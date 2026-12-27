package com.arryn.frontiermode.bosstell.common.bundle;

import com.arryn.frontiermode.FrontierKeys;
import com.arryn.frontiermode.bosstell.common.fixture.LastGatewayFixture;
import com.arryn.satchel.common.bundle.Capability;
import com.arryn.satchel.common.bundle.SatchelBundle;
import com.arryn.satchel.common.identity.BundleKey;
import com.arryn.satchel.common.jig.level.LevelScope;

import java.util.Optional;

/**
 * The Tell module's saved bundle on {@code TELL_JIG}, hosting {@link LastGatewayFixture}. It exists in the End alone.
 * On a level and not on a player, because Satchel saves one record per bundle, which every player would share.
 */
// see wiki frontiermode/architecture/special-compass § Enchanted in the End
public final class LastGatewayBundle extends SatchelBundle {

    public LastGatewayBundle(LevelScope scope, BundleKey<LastGatewayBundle> key) {
        super(scope, key);
    }

    /** Satchel saves and loads a bundle only when the bundle itself asks for it, whatever its jig allows. */
    @Override
    public int required() {
        return Capability.PERSISTENCE.bit();
    }

    public Optional<LastGatewayFixture> lastGateway() {
        return get(FrontierKeys.LAST_GATEWAY);
    }
}
