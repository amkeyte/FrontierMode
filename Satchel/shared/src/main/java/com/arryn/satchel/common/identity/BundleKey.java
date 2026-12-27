package com.arryn.satchel.common.identity;

import com.arryn.satchel.common.bundle.SatchelBundle;

import java.util.UUID;

/**
 * Names a bundle. A module keeps one as a constant, declares its bundle under it and asks for the bundle with
 * it.
 */
public final class BundleKey<T extends SatchelBundle>
        extends SatchelKey<T> {

    /** Names a bundle of class {@code type}. The id comes from the name. */
    public BundleKey(String name, Class<T> type) {
        super(name, type);
    }

    /**
     * For a key read back from somewhere that also stored its id.
     *
     * @throws IllegalStateException if {@code id} is not the one {@code name} gives
     */
    public BundleKey(UUID id, String name, Class<T> type) {
        super(id, name, type);
    }
}
