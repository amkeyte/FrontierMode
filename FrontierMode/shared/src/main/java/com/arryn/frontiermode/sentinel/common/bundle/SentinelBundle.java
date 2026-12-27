package com.arryn.frontiermode.sentinel.common.bundle;

import com.arryn.frontiermode.FrontierKeys;
import com.arryn.frontiermode.sentinel.common.fixture.SentinelFixture;
import com.arryn.satchel.common.bundle.Capability;
import com.arryn.satchel.common.bundle.SatchelBundle;
import com.arryn.satchel.common.identity.BundleKey;
import com.arryn.satchel.common.jig.level.LevelScope;

import java.util.Optional;

/**
 * The Sentinel module's level bundle on {@code SENTINEL_JIG}, holding {@link SentinelFixture}. It is a bundle of its
 * own so that Sentinels coming and going never send the boss records again.
 *
 * <p>It requires networking only: the fixture holds the Sentinels present now, which rebuild from presence after a
 * restart, so nothing is saved.
 */
// see wiki frontiermode/architecture/sentinels/records § SentinelFixture: the synced record
public final class SentinelBundle extends SatchelBundle {

    public SentinelBundle(
            LevelScope scope,
            BundleKey<SentinelBundle> key
    ) {
        super(scope, key);
    }

    @Override
    public int required() {
        return Capability.NETWORKING.bit();
    }

    public Optional<SentinelFixture> markers() {
        return get(FrontierKeys.SENTINEL);
    }
}
