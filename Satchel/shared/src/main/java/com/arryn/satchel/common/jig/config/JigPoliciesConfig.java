package com.arryn.satchel.common.jig.config;

/**
 * Policy configuration for a Jig.
 *
 * <p>
 * Policies describe *constraints and guarantees*, not behavior:
 * <ul>
 *   <li>Side applicability</li>
 *   <li>Readiness</li>
 *   <li>Synchronization</li>
 *   <li>Persistence</li>
 *   <li>Error handling</li>
 *   <li>Diagnostics</li>
 *   <li>Capabilities</li>
 * </ul>
 *
 * <p>
 * This class is a category lens over shared preset state.
 * It owns no logic and performs no validation.
 */
public abstract class JigPoliciesConfig {

    /** For a jig kind's config to extend. */
    protected JigPoliciesConfig() {}

    /* =============================================================
     * Accessors
     * ========================================================== */

    /** Whether the jig is enabled. Nothing reads this: a registered jig is always installed. */
    public boolean enabled() {
        return presets().enabled;
    }

    /** The side or sides the jig applies to. Nothing reads this: the registration decides. */
    public JigPolicies.SideApplicability sideApplicability() {
        return presets().sideApplicability;
    }

    /** When a scope may be used. */
    public JigPolicies.Readiness readiness() {
        return presets().readiness;
    }

    /** How the jig's bundles are expected to sync. */
    public JigPolicies.Sync sync() {
        return presets().sync;
    }

    /** Whether the jig's bundles are saved, and when. */
    public JigPolicies.Persistence persistence() {
        return presets().persistence;
    }

    /** How each kind of failure is meant to be answered. */
    public JigPolicies.Errors errors() {
        return presets().errors;
    }

    /** What the jig logs about itself. */
    public JigPolicies.Diagnostics diagnostics() {
        return presets().diagnostics;
    }

    /** What the jig's bundles are allowed to use: saving, networking and a clock. */
    public JigPolicies.Capabilities capabilities() {
        return presets().capabilities;
    }

    /**
     * Mob jigs only: how many mobs the jig may hold interest in at once. Exceeding it crashes,
     * naming the jig and a few UUIDs. It is the diagnostic for a module that forgets
     * {@code lostInterest}. Default {@value #DEFAULT_MAX_INTEREST}.
     */
    public int maxInterest() {
        return presets().maxInterest;
    }

    /** The default of {@link #maxInterest()}. */
    public static final int DEFAULT_MAX_INTEREST = 500;

    /* =============================================================
     * Mutators (fluent)
     * ========================================================== */

    /**
     * Sets this mob jig's interest cap; see {@link #maxInterest()}.
     */
    public JigPoliciesConfig maxInterest(int max) {
        if (max < 1) throw new IllegalArgumentException("maxInterest must be at least 1, got " + max);
        presets().maxInterest = max;
        return this;
    }

    /** Sets whether the jig is enabled. Nothing reads this. */
    public JigPoliciesConfig enabled(boolean enabled) {
        presets().enabled = enabled;
        return this;
    }

    /** Sets the side or sides the jig applies to. Nothing reads this: the registration decides. */
    public JigPoliciesConfig sideApplicability(
            JigPolicies.SideApplicability side
    ) {
        presets().sideApplicability = side;
        return this;
    }

    /** Sets when a scope may be used. */
    public JigPoliciesConfig readiness(JigPolicies.Readiness policy) {
        presets().readiness = policy;
        return this;
    }

    /** Sets how the jig's bundles are expected to sync. */
    public JigPoliciesConfig sync(JigPolicies.Sync policy) {
        presets().sync = policy;
        return this;
    }

    /** Sets whether the jig's bundles are saved, and when. */
    public JigPoliciesConfig persistence(JigPolicies.Persistence policy) {
        presets().persistence = policy;
        return this;
    }

    /** Sets how each kind of failure is meant to be answered. */
    public JigPoliciesConfig errors(JigPolicies.Errors policy) {
        presets().errors = policy;
        return this;
    }

    /** Sets what the jig logs about itself. */
    public JigPoliciesConfig diagnostics(JigPolicies.Diagnostics policy) {
        presets().diagnostics = policy;
        return this;
    }

    /** Sets what the jig's bundles are allowed to use. */
    public JigPoliciesConfig capabilities(JigPolicies.Capabilities policy) {
        presets().capabilities = policy;
        return this;
    }

    /* =============================================================
     * Preset access
     * ========================================================== */

    /** The stored values these methods read and write. */
    protected abstract Presets presets();

    /* =============================================================
     * Preset node (owned by JigConfig)
     * ========================================================== */

    /** The stored values behind a {@link JigPoliciesConfig}. */
    public static class Presets {

        /**
         * Whether this jig is enabled at all.
         */
        public boolean enabled = true;

        /**
         * Which logical side(s) this jig applies to.
         */
        public JigPolicies.SideApplicability sideApplicability;

        /**
         * Readiness policy (when a scope is considered usable).
         */
        public JigPolicies.Readiness readiness;

        /**
         * Synchronization policy.
         */
        public JigPolicies.Sync sync;

        /**
         * Persistence policy.
         */
        public JigPolicies.Persistence persistence;

        /**
         * Error handling policy.
         */
        public JigPolicies.Errors errors;

        /**
         * Diagnostic / logging policy.
         */
        public JigPolicies.Diagnostics diagnostics;

        /**
         * Declared capabilities (clock, networking, persistence, etc.).
         */
        public JigPolicies.Capabilities capabilities;

        /**
         * Mob jigs only: the interest cap.
         */
        public int maxInterest = DEFAULT_MAX_INTEREST;
    }
}
