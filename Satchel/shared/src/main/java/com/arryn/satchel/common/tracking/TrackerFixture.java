package com.arryn.satchel.common.tracking;

import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.bundle.SatchelBundle;
import com.arryn.satchel.common.fixture.SatchelFixture;

import java.util.function.LongConsumer;
import java.util.function.LongSupplier;

/** Counts what SatchelHealth sees happen to one scope: loads, unloads and ticks. Saved between runs. */
public final class TrackerFixture extends SatchelFixture {

    private long loads;
    private long unloads;
    private long externalTicks;
    private long internalTicks;


    /** Registers the four counts as saved fields. */
    public TrackerFixture() {
        registerLong("loads", () -> loads, val -> loads = val);
        registerLong("unloads", () -> unloads, val -> unloads = val);
        registerLong("externalTicks", () -> externalTicks, val -> externalTicks = val);
        registerLong("internalTicks", () -> internalTicks, val -> internalTicks = val);
    }

    /** Counts a load, and marks the bundle dirty on the server. */
    public void countLoaded() {
        loads++;
        markDirtyOnServer();
    }

    /** Counts an unload, and marks the bundle dirty on the server. */
    public void countUnloaded() {
        unloads++;
        markDirtyOnServer();
    }

    /**
     * Only the server's copy is saved and synced. A client bundle is a read-only mirror, and the client
     * engine warns when one is dirty, so the client keeps counting and marks nothing.
     */
    private void markDirtyOnServer() {
        if (Satchel.isServer()) markDirty();
    }

    /**
     * Counts a tick seen from outside the bundle. It does not mark the bundle dirty: the count is saved with
     * the next change that does.
     */
    public void countExternalTick() {
        externalTicks++;
        //does not mark dirty. catch it at unload.
    }

    @Override
    public void onJigTick() {
        internalTicks++;
        //does not mark dirty. catch it at unload.
    }

    @Override
    public String toString() {
        return "TrackerFixture{" +
                "loads=" + loads +
                ", unloads=" + unloads +
                ", externalTicks=" + externalTicks +
                ", internalTicks=" + internalTicks +
                '}';
    }
}
