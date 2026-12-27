package com.arryn.satchel.common.jig.config;

import com.arryn.satchel.common.jig.guts.SatchelScope;

/**
 * Bundle schema configuration for a Jig.
 *
 * <p>
 * Responsible for declaring the bundle schema that a jig
 * exposes and consumes.
 *
 * <p>
 * This is a pure configuration category:
 * <ul>
 *   <li>No lifecycle logic</li>
 *   <li>No persistence logic</li>
 *   <li>No engine coupling</li>
 * </ul>
 */
public abstract class JigBundlesConfig<S extends SatchelScope> {

    /** For a jig kind's config to extend. */
    protected JigBundlesConfig() {}

    /* =============================================================
     * Accessors
     * ========================================================== */

    /** The bundles this jig declares. */
    public JigBundles.Schema<S> schema() {
        return presets().schema;
    }

    /* =============================================================
     * Mutators (fluent)
     * ========================================================== */

    /** Sets the bundles this jig declares. Required, so a jig that holds no data sets an empty one. */
    public JigBundlesConfig<S> schema(JigBundles.Schema<S> schema) {
        presets().schema = schema;
        return this;
    }

    /* =============================================================
     * Preset access
     * ========================================================== */

    /** The stored values these methods read and write. */
    protected abstract Presets<S> presets();

    /* =============================================================
     * Preset node (owned by JigConfig)
     * ========================================================== */

    /** The stored values behind a {@link JigBundlesConfig}. */
    public static class Presets<S extends SatchelScope> {

        /**
         * Bundle schema exposed by this jig.
         * Required.
         */
        public JigBundles.Schema<S> schema;
    }
}
