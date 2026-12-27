package com.arryn.satchel.common.jig.config;

import com.arryn.satchel.common.jig.guts.ScopeCoupler;
import com.arryn.satchel.common.jig.guts.SatchelJig;
import com.arryn.satchel.common.jig.guts.SatchelScope;
import net.minecraft.world.level.Level;

import java.util.function.Function;

/**
 * Identity and scope binding configuration for a Jig.
 *
 * <p>
 * Responsible for:
 * <ul>
 *   <li>Declaring jig implementation type</li>
 *   <li>Declaring coupler implementation type</li>
 *   <li>Declaring scope and source types</li>
 *   <li>Declaring logical side applicability</li>
 *   <li>Deriving scopes from source objects</li>
 *   <li>Deriving stable UUIDs for scopes</li>
 * </ul>
 *
 * <p>
 * This class is a category lens over shared preset state.
 * It owns no data and performs no validation.
 */
public abstract class JigBindingConfig<S extends SatchelScope, SRC> {

    /** For a jig kind's config to extend. */
    protected JigBindingConfig() {}

    /* =============================================================
     * Accessors
     * ========================================================== */

    /** The class of the jig to create. */
    public Class<? extends SatchelJig<S>> jigType() {
        return presets().jigType;
    }

    /** The class of the jig's coupler. */
    public Class<? extends ScopeCoupler> couplerType() {
        return presets().couplerClass;
    }

    /** The class of the jig's scopes. */
    public Class<S> scopeType() {
        return presets().scopeType;
    }

    /**
     * The class of game object a scope is made from. An object of any other class never reaches the {@link
     * #scopeResolver()}.
     */
    public Class<SRC> sourceType() {
        return presets().sourceType;
    }

    /** The side or sides the jig applies to. The compiler sets it from the registration. */
    public JigPolicies.SideApplicability sideApplicability() {
        return presets().sideApplicability;
    }

    /** What finds the scope for a game object. */
    public JigBinding.ScopeResolver<S> scopeResolver() {
        return presets().scopeResolver;
    }

    /** What derives a scope's id from its game object. */
    public JigBinding.UuidDerterminer<SRC> uuidDeriver() {
        return presets().uuidDeterminer;
    }

    /** What finds the level a scope is in, or null if none was set. */
    public Function<S, Level> referenceLevelResolver(){return presets().referenceLevel;}


    /* =============================================================
     * Mutators (fluent)
     * ========================================================== */

    /** Sets the class of the jig to create. It needs a public constructor with no arguments. */
    public JigBindingConfig<S, SRC> jigType(
            Class<? extends SatchelJig<S>> type
    ) {
        presets().jigType = type;
        return this;
    }

    /** Sets the class of the jig's coupler. It needs a public constructor with no arguments. */
    public JigBindingConfig<S, SRC> couplerType(
            Class<? extends ScopeCoupler> type
    ) {
        presets().couplerClass = type;
        return this;
    }

    /** Sets the class of the jig's scopes. */
    public JigBindingConfig<S, SRC> scopeType(
            Class<S> type
    ) {
        presets().scopeType = type;
        return this;
    }

    /** Sets the class of game object a scope is made from. */
    public JigBindingConfig<S, SRC> sourceType(
            Class<SRC> type
    ) {
        presets().sourceType = type;
        return this;
    }

    /**
     * Declares the side this jig applies to.
     *
     * @deprecated the registration owns the side: register with {@code Satchel.registerJig(side,
     *             factory)} and leave this unset, and the booter stamps the registration's side on.
     *             A config that sets a side other than the one it is registered under crashes boot.
     *             Kept for configs registered through {@code Satchel.registerJigConfig(config)}.
     */
    @Deprecated
    public JigBindingConfig<S, SRC> sideApplicability(
            JigPolicies.SideApplicability side
    ) {
        presets().sideApplicability = side;
        return this;
    }

    /** Sets what finds the scope for a game object. */
    public JigBindingConfig<S, SRC> scopeResolver(
            JigBinding.ScopeResolver<S> resolver
    ) {
        presets().scopeResolver = resolver;
        return this;
    }

    /** Sets what derives a scope's id from its game object. */
    public JigBindingConfig<S, SRC> UUIDDeterminer(
            JigBinding.UuidDerterminer<SRC> deriver
    ) {
        presets().uuidDeterminer = deriver;
        return this;
    }

    /**
     * Sets the resolver {@code ScopeEngine_Server.resolveServerLevel} uses to find the
     * {@code ServerLevel} a persistence/networking/clock capability needs (see
     * {@code ScopeInfo#referenceLevel()}). Only ever consulted server-side. {@code LevelJigConfig}
     * defaults it to {@code LevelScope::level}; a consumer whose jig config, like
     * {@code PlayerJigConfig}, has no single correct default supplies its own here.
     */
    // see SAT_063
    public JigBindingConfig<S, SRC> referenceLevel(
            Function<S, Level> resolver
    ) {
        presets().referenceLevel = resolver;
        return this;
    }

    /* =============================================================
     * Preset access
     * ========================================================== */

    /** The stored values these methods read and write. */
    protected abstract Presets<S, SRC> presets();

    /* =============================================================
     * Preset node (owned by JigConfig)
     * ========================================================== */

    /** The stored values behind a {@link JigBindingConfig}. */
    public static class Presets<S extends SatchelScope, SRC> {

        /**
         * Concrete jig implementation type.
         * Required.
         */
        public Class<? extends SatchelJig<S>> jigType;

        /**
         * Concrete coupler implementation type.
         * Required.
         */
        public Class<? extends ScopeCoupler> couplerClass;

        /**
         * Concrete scope type.
         * Required.
         */
        public Class<S> scopeType;

        /**
         * Concrete source type.
         * Required.
         */
        public Class<SRC> sourceType;

        /**
         * Logical side applicability.
         * Required.
         */
        public JigPolicies.SideApplicability sideApplicability;

        /**
         * Resolves a scope instance from an opaque source object.
         * Required.
         */
        public JigBinding.ScopeResolver<S> scopeResolver;

        /**
         * Derives a determinant UUID for a scope from its source.
         * Required unless scopes are ephemeral.
         */
        public JigBinding.UuidDerterminer<SRC> uuidDeterminer;

        /** Finds the level a scope is in. Optional, null if not set. */
        public Function<S, Level> referenceLevel;
    }
}
