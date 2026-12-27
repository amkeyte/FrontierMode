package com.arryn.satchel.common.tracking;

import com.arryn.satchel.common.bundle.Capability;
import com.arryn.satchel.common.bundle.SatchelBundle;
import com.arryn.satchel.common.identity.BundleKey;
import com.arryn.satchel.common.jig.guts.SatchelScope;

/** SatchelHealth's bundle on a mob scope. Saved, and not sent to clients. */
public final class MobTrackerBundle extends SatchelBundle {

    /** Made by the jig's bundle declaration, once per scope. */
    public MobTrackerBundle(
            SatchelScope scope,
            BundleKey<MobTrackerBundle> key
    ) {
        super(scope, key);
    }

    @Override
    public int required() {
        return Capability.PERSISTENCE.bit();
    }
}
