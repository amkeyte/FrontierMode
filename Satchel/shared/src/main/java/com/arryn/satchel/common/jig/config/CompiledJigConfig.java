package com.arryn.satchel.common.jig.config;

import com.arryn.satchel.common.identity.JigKey;

import java.util.Objects;

/**
 * One jig's finished configuration for one side: its key and its five parts. {@link JigConfigCompiler} builds
 * it from a {@link JigConfig} that passed validation, and Satchel hands the same one to the jig, its coupler,
 * its engine and every scope it creates. The parts are the config's own objects, not copies.
 */
public final class CompiledJigConfig {

    private final JigKey<?> jigKey;

    private final JigBindingConfig<?,?> binding;
    private final JigExecutionConfig execution;
    private final JigPoliciesConfig policies;
    private final JigBundlesConfig<?> bundles;
    private final JigTrinketsConfig trinkets;

    /** Holds the parts as given. {@link JigConfigCompiler#compileForSide} calls this. */
    public CompiledJigConfig(
            JigKey<?> jigKey,
            JigBindingConfig<?,?> binding,
            JigExecutionConfig execution,
            JigPoliciesConfig policies,
            JigBundlesConfig<?> bundles,
            JigTrinketsConfig trinkets
    ) {
        this.jigKey = Objects.requireNonNull(jigKey);
        this.binding = Objects.requireNonNull(binding);
        this.execution = Objects.requireNonNull(execution);
        this.policies = Objects.requireNonNull(policies);
        this.bundles = Objects.requireNonNull(bundles);
        this.trinkets = Objects.requireNonNull(trinkets);
    }

    /** The key of the jig this configures. */
    public JigKey<?> jigKey() { return jigKey; }

    /** What the jig tracks: its types, how a scope is found and how a scope's id is derived. */
    public JigBindingConfig<?,?> binding() { return binding; }

    /** Which parts of the tick the jig takes part in, and its event handlers. */
    public JigExecutionConfig execution() { return execution; }

    /** What the jig may do and how it behaves. */
    public JigPoliciesConfig policies() { return policies; }

    /** The bundles and fixtures the jig holds. */
    public JigBundlesConfig<?> bundles() { return bundles; }

    /** The Trinkets the jig's scopes hold. */
    public JigTrinketsConfig trinkets() { return trinkets; }
}
