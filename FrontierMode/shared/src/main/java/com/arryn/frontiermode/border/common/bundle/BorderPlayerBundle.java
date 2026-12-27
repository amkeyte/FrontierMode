package com.arryn.frontiermode.border.common.bundle;

import com.arryn.frontiermode.FrontierKeys;
import com.arryn.frontiermode.border.common.fixture.BorderPlayerStatusFixture;
import com.arryn.satchel.common.bundle.SatchelBundle;
import com.arryn.satchel.common.identity.BundleKey;
import com.arryn.satchel.common.jig.guts.SatchelScope;

import java.util.Optional;

/**
 * The player-scoped bundle of {@link BorderPlayerStatusFixture} and {@code WildsTellFixture}.
 * {@code BorderPlayerJig.build()} declares both.
 */
public final class BorderPlayerBundle extends SatchelBundle {

    public BorderPlayerBundle(
            SatchelScope owner,
            BundleKey<BorderPlayerBundle> key
    ) {
        super(owner, key);
    }

    public Optional<BorderPlayerStatusFixture> status() {
        return get(FrontierKeys.BORDER_PLAYER_STATUS);
    }
}
