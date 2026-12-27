package com.arryn.satchel.common.jig.config;

import com.arryn.satchel.common.lifecycle.EventHandlers;

/**
 * Execution and lifecycle participation configuration for a Jig.
 *
 * <p>
 * Controls *when* a jig participates in execution phases and
 * which lifecycle handlers are attached.
 */
public abstract class JigExecutionConfig {

    /** For a jig kind's config to extend. */
    protected JigExecutionConfig() {}

    /* =============================================================
     * Accessors
     * ========================================================== */

    /** Which parts of the tick the jig takes part in. */
    public JigPolicies.Lifecycle lifecycle() {
        return presets().lifecycle;
    }

    /** The jig's handlers on Satchel's event bus, or null if it has none. */
    public EventHandlers eventHandlers() {
        return presets().eventHandlers;
    }

    /* =============================================================
     * Mutators (fluent)
     * ========================================================== */

    /** Sets which parts of the tick the jig takes part in. */
    public JigExecutionConfig lifecycle(JigPolicies.Lifecycle lifecycle) {
        presets().lifecycle = lifecycle;
        return this;
    }

    /**
     * Directly assign fully-constructed event handlers.
     */
    public JigExecutionConfig eventHandlers(EventHandlers handlers) {
        presets().eventHandlers = handlers;
        return this;
    }

    /**
     * Convenience builder for inline handler declaration.
     *
     * <p>
     * The builder is transient; calling {@code build()} installs
     * the resulting {@link EventHandlers} into this config.
     */
    public EventHandlers.Builder eventHandlersBuilder() {
        return new EventHandlers.Builder() {
            @Override
            public EventHandlers build() {
                EventHandlers built = super.build();
                presets().eventHandlers = built;
                return built;
            }
        };
    }

    /* =============================================================
     * Preset access
     * ========================================================== */

    /** The stored values these methods read and write. */
    protected abstract Presets presets();

    /* =============================================================
     * Preset node (owned by JigConfig)
     * ========================================================== */

    /** The stored values behind a {@link JigExecutionConfig}. */
    public static class Presets {

        /**
         * Declares which lifecycle phases this jig participates in.
         */
        public JigPolicies.Lifecycle lifecycle;

        /**
         * Finalized lifecycle handlers (optional).
         */
        public EventHandlers eventHandlers;
    }
}
