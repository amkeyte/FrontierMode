package com.arryn.frontiermode.boss.common.bundle;

import com.arryn.frontiermode.FrontierKeys;
import com.arryn.frontiermode.boss.common.fixture.BossFixture;
import com.arryn.satchel.common.bundle.Capability;
import com.arryn.satchel.common.bundle.SatchelBundle;
import com.arryn.satchel.common.identity.BundleKey;
import com.arryn.satchel.common.jig.level.LevelScope;
import net.minecraft.world.level.Level;

import java.util.Optional;


/** The level-scoped bundle of {@link BossFixture}. {@code BossJigConfig} declares it. */
public final class BossBundle extends SatchelBundle {

    public BossBundle(
            LevelScope scope,
            BundleKey<BossBundle> key
    ) {
        super(scope, key);
    }

    /**
     * Persistence and networking, declared here as well as in {@code BossJigConfig}'s capabilities, because the engine
     * reads the requirement from the bundle. {@link BossFixture} pushes its changes with {@code forceSync()}, which the
     * engine refuses on a bundle without the networking bit, and a client's bundle without it never receives a parcel.
     */
    @Override
    public int required() {
        return Capability.PERSISTENCE.bit() | Capability.NETWORKING.bit();
    }

    public Level level() {
        return ((LevelScope) scope).level();
    }


    public Optional<BossFixture> boss() {
        return get(FrontierKeys.BOSS);
    }
}
