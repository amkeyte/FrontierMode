package com.arryn.satchel.common.jig.mob;

import com.arryn.satchel.common.identity.JigKey;
import com.arryn.satchel.common.jig.config.*;
import com.arryn.satchel.common.jig.guts.SatchelJig;
import com.arryn.satchel.common.jig.level.LevelJigConfig;
import com.arryn.satchel.common.jig.mob.MobJig;
import com.arryn.satchel.common.jig.mob.MobScope;
import com.arryn.satchel.common.jig.mob.MobScopeCoupler;
import com.arryn.satchel.common.jig.player.PlayerJigConfig;
import net.minecraft.world.entity.Mob;

/**
 * The config-side half of {@code MobJig}, mirroring {@link PlayerJigConfig}'s four-category-lens
 * shape structurally, with one deliberate departure: this class ships <b>no default
 * {@code sideApplicability}</b>. Unlike {@link LevelJigConfig}'s {@code SERVER} default (which
 * Border overrides to {@code BOTH} for its own client-rendering needs) or
 * {@link PlayerJigConfig}'s own {@code SERVER} default, Satchel itself shouldn't assume
 * mob-scoped state is forever server-only just because the first named consumer (Boss,
 * defeat-detection) happens to be. Each consumer's own {@code MobJigConfig} instance must call
 * {@code .binding().sideApplicability(...)} explicitly before registering --
 * {@link JigConfigValidator} throws loudly at compile time if it's left unset, by design, not as
 * a bug to route around.
 */
// see RM_SAT_021
public class MobJigConfig extends JigConfig<MobScope, Mob> {

    private final Binding binding = new Binding();
    private final Bundles bundles = new Bundles();
    private final Policies policies = new Policies();
    private final Execution execution = new Execution();
    private final Trinkets trinkets = new Trinkets();

    /** A config for the jig {@code key} names. */
    public MobJigConfig(JigKey<? extends SatchelJig<MobScope>> key) {
        super(key);
    }

    @Override
    protected Presets<MobScope, Mob> createPresets() {

        Presets<MobScope, Mob> p = new Presets<>();

        // -------------------------------------------------
        // Binding (identity-level)
        // -------------------------------------------------
        p.binding.jigType = MobJig.class; // REQUIRED -- must be set by author
        p.binding.couplerClass = MobScopeCoupler.class; // REQUIRED -- must be set by author
        p.binding.scopeType = MobScope.class;
        p.binding.sourceType = Mob.class;
        // sideApplicability intentionally left unset -- see class docs. JigConfigValidator
        // throws IllegalStateException("Jig ... missing sideApplicability") if a consumer forgets
        // to set it before registering.
        p.binding.scopeResolver = MobScope::resolveScope;
        p.binding.uuidDeterminer = MobScope::resolveUUID;
        // No referenceLevel default, same gap PlayerJigConfig leaves open and for the same
        // reason -- a MobScope has no single Level it's intrinsically tied to independent of
        // which entity it wraps. A consumer whose bundle declares Capability.PERSISTENCE/
        // NETWORKING/CLOCK in its own required() (SAT_053) must ALSO set this jig's
        // capabilities().allowsPersistence()/allowsNetworking()/allowsClock() accordingly (the
        // engine throws if the bundle asks for something this jig doesn't allow), and must
        // supply its own referenceLevelResolver via .binding().referenceLevel(...).

        // -------------------------------------------------
        // Execution
        // -------------------------------------------------
        p.execution.lifecycle = MobJigLifecycle.VALUE;

        // -------------------------------------------------
        // Policies
        // -------------------------------------------------
        p.policies.readiness = JigPolicies.Readiness.defaults();
        p.policies.sync = JigPolicies.Sync.defaults();
        p.policies.persistence = JigPolicies.Persistence.defaults();
        p.policies.errors = JigPolicies.Errors.defaults();
        p.policies.diagnostics = JigPolicies.Diagnostics.defaults();
        p.policies.capabilities = JigPolicies.Capabilities.defaults();

        // -------------------------------------------------
        // Bundles (left for the real consumer, same as LevelJigConfig/PlayerJigConfig)
        // -------------------------------------------------
        // p.bundles.schema = ... -- a consumer must call .bundles().schema(...) before
        // registering; JigConfigValidator rejects a config with no schema.

        return p;
    }

    @Override
    public JigBindingConfig<MobScope, Mob> binding() {
        return binding;
    }

    @Override
    public JigBundlesConfig<MobScope> bundles() {
        return bundles;
    }

    @Override
    public JigPoliciesConfig policies() {
        return policies;
    }

    @Override
    public JigExecutionConfig execution() {
        return execution;
    }

    @Override
    public JigTrinketsConfig trinkets() {
        return trinkets;
    }

    private final class Binding
            extends JigBindingConfig<MobScope, Mob> {

        @Override
        protected Presets<MobScope, Mob> presets() {
            return MobJigConfig.this.presets().binding;
        }
    }

    private final class Bundles
            extends JigBundlesConfig<MobScope> {

        @Override
        protected Presets<MobScope> presets() {
            return MobJigConfig.this.presets().bundles;
        }
    }

    private final class Policies
            extends JigPoliciesConfig {

        @Override
        protected Presets presets() {
            return MobJigConfig.this.presets().policies;
        }
    }

    private final class Execution
            extends JigExecutionConfig {

        @Override
        protected Presets presets() {
            return MobJigConfig.this.presets().execution;
        }
    }

    private final class Trinkets
            extends JigTrinketsConfig {

        @Override
        protected Presets presets() {
            return MobJigConfig.this.presets().trinkets;
        }
    }

    /** The lifecycle a mob jig has unless its module sets another. */
    public static final class MobJigLifecycle {

        /** Ticks on, execution pulse off. A jig that saves or syncs turns the pulse on. */
        public static final JigPolicies.Lifecycle VALUE =
                JigPolicies.Lifecycle.defaults()
                        .withTick(true)
                        .withExecutionPulse(false);
    }
}
