package com.arryn.satchel.common.bundle;

import com.arryn.satchel.common.jig.guts.SatchelScope;
import com.arryn.satchel.common.identity.BundleKey;
import com.arryn.satchel.common.jig.guts.ScopeInfoImpl;

/**
 * Engine-installed callback behind {@link SatchelBundle#pulseSync}: sends a bundle's current state each time
 * its sync interval has passed. The server's engine installs one that sends; the client's installs one that
 * does nothing.
 */
@FunctionalInterface
public interface BundleSyncDelegate {
    /**
     * Sends {@code bundle}'s current state to the clients that should have it.
     *
     * @param info the scope the bundle belongs to
     * @param key the bundle's key
     */
    void sync(
        ScopeInfoImpl info,
        BundleKey<?> key,
        SatchelBundle bundle);
}
