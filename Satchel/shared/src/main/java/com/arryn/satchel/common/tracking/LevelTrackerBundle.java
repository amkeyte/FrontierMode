package com.arryn.satchel.common.tracking;

import com.arryn.satchel.common.bundle.Capability;
import com.arryn.satchel.common.bundle.SatchelBundle;
import com.arryn.satchel.common.identity.BundleKey;
import com.arryn.satchel.common.jig.guts.SatchelScope;

/** SatchelHealth's bundle on a level scope. Saved, and sent to clients. */
public final class LevelTrackerBundle extends SatchelBundle {

    /** Made by the jig's bundle declaration, once per scope. */
    public LevelTrackerBundle(
            SatchelScope scope,
            BundleKey<LevelTrackerBundle> key
    ) {
        super(scope, key);
    }

    @Override
    public int required() {
        return Capability.PERSISTENCE.bit() | Capability.NETWORKING.bit();
    }
}
