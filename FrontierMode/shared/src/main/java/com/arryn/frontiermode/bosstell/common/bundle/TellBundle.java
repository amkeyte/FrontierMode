package com.arryn.frontiermode.bosstell.common.bundle;

import com.arryn.frontiermode.FrontierKeys;
import com.arryn.frontiermode.bosstell.common.fixture.BossTellFixture;
import com.arryn.satchel.common.bundle.SatchelBundle;
import com.arryn.satchel.common.identity.BundleKey;
import com.arryn.satchel.common.jig.level.LevelScope;
import net.minecraft.world.level.Level;

import java.util.Optional;

/**
 * The Tell module's level bundle on {@code TELL_JIG}, holding {@link BossTellFixture} and nothing else. It is not
 * saved: the fixture's tick counter, random source and sound rotation are all runtime, and the Border's {@code "tell"}
 * curve is in Border's own fixture.
 */
// see wiki frontiermode/architecture/discovery-systems § Environmental Tells
public final class TellBundle extends SatchelBundle {

    public TellBundle(LevelScope scope, BundleKey<TellBundle> key) {
        super(scope, key);
    }

    public Level level() {
        return ((LevelScope) scope).level();
    }

    public Optional<BossTellFixture> tell() {
        return get(FrontierKeys.BOSS_TELL);
    }
}
