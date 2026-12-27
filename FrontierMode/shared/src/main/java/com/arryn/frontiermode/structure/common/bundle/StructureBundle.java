package com.arryn.frontiermode.structure.common.bundle;

import com.arryn.frontiermode.FrontierKeys;
import com.arryn.frontiermode.structure.common.fixture.CairnFixture;
import com.arryn.satchel.common.bundle.Capability;
import com.arryn.satchel.common.bundle.SatchelBundle;
import com.arryn.satchel.common.identity.BundleKey;
import com.arryn.satchel.common.jig.guts.SatchelScope;

import java.util.Optional;

/**
 * The level's bundle for {@link CairnFixture}. It is named for the concern and not the fixture, so a second structure's
 * fixture can join it.
 */
// see wiki frontiermode/architecture/cairn § Module: StructureModule, not BossBundle or BossTellModule
public final class StructureBundle extends SatchelBundle {

    public StructureBundle(
            SatchelScope owner,
            BundleKey<StructureBundle> key
    ) {
        super(owner, key);
    }

    /**
     * Persistence. The engine loads and saves a bundle only when the bundle itself asks for it here, whatever its jig's
     * policy says. Without this, every Cairn record would be lost on a restart, leaving the blocks standing with
     * nothing behind the cap.
     */
    @Override
    public int required() {
        return Capability.PERSISTENCE.bit();
    }

    public Optional<CairnFixture> cairn() {
        return get(FrontierKeys.CAIRN);
    }
}
