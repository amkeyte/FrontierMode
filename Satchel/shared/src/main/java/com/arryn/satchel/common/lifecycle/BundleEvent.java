package com.arryn.satchel.common.lifecycle;

import com.arryn.satchel.common.bundle.SatchelBundle;
import com.arryn.satchel.common.jig.guts.ScopeInfo;

import java.util.Objects;

/**
 * Something happened to a bundle: it loaded, ticked or is unloading. Posted on the bus of the side the bundle
 * is on, for every jig's bundles.
 */
public abstract sealed class BundleEvent
        permits BundleEvent.Loaded,
        BundleEvent.Tick,
        BundleEvent.Unloaded {

    private final ScopeInfo scope;
    private final SatchelBundle bundle;

    /** An event about {@code bundle}, in the scope {@code scopeInfo} describes. */
    protected BundleEvent(ScopeInfo scopeInfo, SatchelBundle bundle) {
        this.scope = Objects.requireNonNull(scopeInfo, "scopeInfo");
        this.bundle = Objects.requireNonNull(bundle, "bundle");
    }

    /** The scope the bundle belongs to. */
    public ScopeInfo scopeInfo() {
        return scope;
    }

    /** The bundle. */
    public SatchelBundle bundle() {
        return bundle;
    }

    /* =============================================================
     * Event types
     * ========================================================== */

    /**
     * The bundle is in use from now on. On a server it is posted once its saved data has been read, and on a
     * client when the bundle is made or its first data arrives.
     */
    public static final class Loaded extends BundleEvent {
        /** Posted by Satchel only. */
        public Loaded(ScopeInfo scopeInfo, SatchelBundle bundle) {
            super(scopeInfo, bundle);
        }
    }

    /**
     * The bundle has just ticked. Posted every tick for every bundle in use, so a consumer should do little.
     */
    public static final class Tick extends BundleEvent {
        /** Posted by Satchel only. */
        public Tick(ScopeInfo scopeInfo, SatchelBundle bundle) {
            super(scopeInfo, bundle);
        }
    }

    /** The bundle is about to be torn down. Its data can still be read. */
    public static final class Unloaded extends BundleEvent {
        /** Posted by Satchel only. */
        public Unloaded(ScopeInfo scopeInfo, SatchelBundle bundle) {
            super(scopeInfo, bundle);
        }
    }
}
