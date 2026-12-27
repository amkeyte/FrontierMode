package com.arryn.satchel.common.jig.config;

import com.arryn.satchel.common.identity.JigKey;
import com.arryn.satchel.common.jig.guts.SatchelJig;
import com.arryn.satchel.common.jig.guts.SatchelScope;

/**
 * Declarative configuration describing how a Jig operates.
 *
 * <p>
 * This class owns the preset tree and exposes category lenses.
 * It contains no engine logic, no lifecycle execution, and no validation.
  * Categories may be migrated out of the top-level config incrementally.
 */
public abstract class JigConfig<S extends SatchelScope, SRC> {

    private final JigKey<? extends SatchelJig<S>> jigKey;
    final Presets<S, SRC> presets;

    /** Starts the config of the jig {@code jigKey}, with the values {@link #createPresets()} gives. */
    protected JigConfig(JigKey<? extends SatchelJig<S>> jigKey) {
        this.jigKey = jigKey;
        this.presets = createPresets();
    }

    /**
     * Subclasses create and specialize their preset tree here.
     * Called exactly once during construction.
     */
    protected abstract Presets<S, SRC> createPresets();

    /* =============================================================
     * Identity
     * ========================================================== */

    /** The key of the jig this configures. */
    public final JigKey<? extends SatchelJig<S>> jigKey() {
        return jigKey;
    }

    /** The stored values behind every part of this config. */
    protected final Presets<S, SRC> presets() {
        return presets;
    }

    /* =============================================================
     * Top-level fields (not yet categorized)
     * ========================================================== */

    /** Always null, because nothing sets it. The jig's class is {@code binding().jigType()}. */
    public Class<? extends SatchelJig<S>> jigType() {
        return presets.jigType;
    }

    /** Always null, because nothing sets it. The scope's class is {@code binding().scopeType()}. */
    public Class<S> scopeType() {
        return presets.scopeType;
    }

    /** Always null, because nothing sets it. The source's class is {@code binding().sourceType()}. */
    public Class<SRC> sourceType() {
        return presets.sourceType;
    }

    /* =============================================================
     * Category accessors
     * ========================================================== */

    // These are intentionally abstract so jig kinds decide
    // which categories they expose.

    /** What the jig tracks: its types, how a scope is found and how a scope's id is derived. */
    public abstract JigBindingConfig<S, SRC> binding();

    /** The bundles and fixtures the jig holds. */
    public abstract JigBundlesConfig<S> bundles();

    /** What the jig may do and how it behaves. */
    public abstract JigPoliciesConfig policies();

    /** Which parts of the tick the jig takes part in, and its event handlers. */
    public abstract JigExecutionConfig execution();

    /** The Trinkets the jig's scopes hold. */
    public abstract JigTrinketsConfig trinkets();

    /* =============================================================
     * Preset root (single instance per config)
     * ========================================================== */

    /** The stored values behind a {@link JigConfig}, in one group for each part. */
    public static class Presets<S extends SatchelScope, SRC> {

        /* -----------------------------
         * Identity (required)
         * -------------------------- */

        Class<? extends SatchelJig<S>> jigType;
        Class<S> scopeType;
        Class<SRC> sourceType;

        /* -----------------------------
         * Category preset nodes
         * -------------------------- */

        /** The values behind {@link JigConfig#binding()}. */
        public final JigBindingConfig.Presets<S, SRC> binding =
                new JigBindingConfig.Presets<>();

        /** The values behind {@link JigConfig#bundles()}. */
        public final JigBundlesConfig.Presets<S> bundles =
                new JigBundlesConfig.Presets<>();

        /** The values behind {@link JigConfig#policies()}. */
        public final JigPoliciesConfig.Presets policies =
                new JigPoliciesConfig.Presets();

        /** The values behind {@link JigConfig#execution()}. */
        public final JigExecutionConfig.Presets execution =
                new JigExecutionConfig.Presets();

        /** The values behind {@link JigConfig#trinkets()}. */
        public final JigTrinketsConfig.Presets trinkets =
                new JigTrinketsConfig.Presets();
    }
}
