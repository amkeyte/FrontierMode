package com.arryn.satchel.common.bundle.builder;

import com.arryn.satchel.common.bundle.SatchelBundle;
import com.arryn.satchel.common.jig.guts.SatchelScope;
import com.arryn.satchel.common.identity.BundleKey;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** One bundle registered through {@link BundleFactories}: its key, how to make it, and its fixtures. */
public final class BundleFactoryEntry<T extends SatchelBundle> {

    /** The bundle's key. */
    public final BundleKey<T> key;

    /** Makes the bundle for a scope. */
    public final Function<SatchelScope, T> bundleFactory;

    /** The fixtures the bundle is registered with, in the order they were added. */
    public final List<FixtureRegistration<?>> fixtureRegistrations =
            new ArrayList<>();

    /** An entry with no fixtures yet. */
    public BundleFactoryEntry(
            BundleKey<T> key,
            Function<SatchelScope, T> bundleFactory
    ) {
        this.key = key;
        this.bundleFactory = bundleFactory;
    }
}
