package com.arryn.frontiermode.keeper.common.bundle;

import com.arryn.frontiermode.FrontierKeys;
import com.arryn.frontiermode.keeper.common.fixture.KeeperFixture;
import com.arryn.satchel.common.bundle.Capability;
import com.arryn.satchel.common.bundle.SatchelBundle;
import com.arryn.satchel.common.identity.BundleKey;
import com.arryn.satchel.common.jig.level.LevelScope;
import net.minecraft.world.level.Level;

import java.util.Optional;

/** The bundle that holds {@link KeeperFixture}, one for each level. It has no logic and no state of its own. */
public final class KeeperBundle extends SatchelBundle {

    public KeeperBundle(
            LevelScope scope,
            BundleKey<KeeperBundle> key
    ) {
        super(scope, key);
    }

    /**
     * Persistent, since the records must survive a restart: the engine asks for the bundle's own declaration as well
     * as the jig's persistence policy. Networked, since the fixture pushes its changes with {@code forceSync()}: the
     * engine refuses that on a bundle that does not declare NETWORKING, and a client bundle that does not declare it
     * never receives a parcel.
     */
    @Override
    public int required() {
        return Capability.PERSISTENCE.bit() | Capability.NETWORKING.bit();
    }

    public Level level() {
        return ((LevelScope) scope).level();
    }

    public Optional<KeeperFixture> keepers() {
        return get(FrontierKeys.KEEPER);
    }
}
