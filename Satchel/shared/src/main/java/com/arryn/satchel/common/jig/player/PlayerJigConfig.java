package com.arryn.satchel.common.jig.player;

import com.arryn.satchel.common.identity.JigKey;
import com.arryn.satchel.common.jig.config.*;
import com.arryn.satchel.common.jig.guts.SatchelJig;
import com.arryn.satchel.common.jig.player.PlayerJig;
import com.arryn.satchel.common.jig.player.PlayerResolver;
import com.arryn.satchel.common.jig.player.PlayerScope;
import com.arryn.satchel.common.jig.player.PlayerScopeCoupler;
import net.minecraft.world.entity.player.Player;

/**
 * The config-side half of {@code PlayerJig}, mirroring
 * {@link com.arryn.satchel.common.jig.level.LevelJigConfig LevelJigConfig}'s four-category-lens
 * shape exactly. Real consumers: FrontierMode's {@code BorderModule} (per-player border
 * evaluation) and Satchel's own {@code PlayerHealthCheck}. The source type is the abstract
 * {@link Player}, not {@code ServerPlayer} -- see {@link PlayerScope}'s own class doc for why.
 * The config declares no side of its own: the registration supplies it
 * ({@code Satchel.registerJig(side, factory)}), and a config registered through
 * {@code registerJigConfig} that leaves it unset reads as {@code SERVER}. A consumer registers
 * {@code BOTH} when it actually wants the client-side path (see
 * {@code PlayerHealthCheck.register()} for the first real consumer doing exactly that).
 */
// see RM_SAT_020, SAT_063
public class PlayerJigConfig extends JigConfig<PlayerScope, Player> {

    private final Binding binding = new Binding();
    private final Bundles bundles = new Bundles();
    private final Policies policies = new Policies();
    private final Execution execution = new Execution();
    private final Trinkets trinkets = new Trinkets();

    /** A config for the jig {@code key} names. */
    public PlayerJigConfig(JigKey<? extends SatchelJig<PlayerScope>> key) {
        super(key);
    }

    @Override
    protected Presets<PlayerScope, Player> createPresets() {

        Presets<PlayerScope, Player> p = new Presets<>();

        // -------------------------------------------------
        // Binding (identity-level)
        // -------------------------------------------------
        p.binding.jigType = PlayerJig.class; // REQUIRED -- must be set by author
        p.binding.couplerClass = PlayerScopeCoupler.class; // REQUIRED -- must be set by author
        p.binding.scopeType = PlayerScope.class;
        p.binding.sourceType = Player.class;
        // sideApplicability intentionally left unset: the registration supplies it. A consumer that
        // actually wants the client-side path (SAT_063 made that real) registers BOTH.
        p.binding.scopeResolver = PlayerResolver::resolveScope;
        p.binding.uuidDeterminer = PlayerResolver::determineUUID;
        // No referenceLevel default, deliberately -- unlike LevelScope, a PlayerScope has no
        // single Level it's intrinsically tied to (that's precisely why this jig kind exists
        // instead of hosting this state on BordersBundle -- see RM_SAT_020's design log). A
        // consumer whose bundle declares Capability.PERSISTENCE/NETWORKING/CLOCK in its own
        // required() (SAT_053) must ALSO set this jig's capabilities().allowsPersistence()/
        // allowsNetworking()/allowsClock() accordingly (the engine throws if the bundle asks for
        // something this jig doesn't allow), and must supply its own referenceLevelResolver via
        // .binding().referenceLevel(...) -- left unset here, the same "no default, consumer's
        // job" gap LevelJigConfig had for referenceLevel before SAT_023 added one, except here
        // there's no single correct default to fall back to, so this isn't a bug to fix later.
        // referenceLevelResolver is only ever consulted server-side (ScopeEngine_Server), so a
        // consumer's own resolver can safely cast down, e.g.
        // scope -> ((ServerPlayer) scope.player()).serverLevel().

        // -------------------------------------------------
        // Execution
        // -------------------------------------------------
        p.execution.lifecycle = PlayerJigLifecycle.VALUE;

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
        // Bundles (left for the real consumer, same as LevelJigConfig)
        // -------------------------------------------------
        // p.bundles.schema = ... -- a consumer must call .bundles().schema(...) before
        // registering; JigConfigValidator rejects a config with no schema.

        return p;
    }

    @Override
    public JigBindingConfig<PlayerScope, Player> binding() {
        return binding;
    }

    @Override
    public JigBundlesConfig<PlayerScope> bundles() {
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
            extends JigBindingConfig<PlayerScope, Player> {

        @Override
        protected Presets<PlayerScope, Player> presets() {
            return PlayerJigConfig.this.presets().binding;
        }
    }

    private final class Bundles
            extends JigBundlesConfig<PlayerScope> {

        @Override
        protected Presets<PlayerScope> presets() {
            return PlayerJigConfig.this.presets().bundles;
        }
    }

    private final class Policies
            extends JigPoliciesConfig {

        @Override
        protected Presets presets() {
            return PlayerJigConfig.this.presets().policies;
        }
    }

    private final class Execution
            extends JigExecutionConfig {

        @Override
        protected Presets presets() {
            return PlayerJigConfig.this.presets().execution;
        }
    }

    private final class Trinkets
            extends JigTrinketsConfig {

        @Override
        protected Presets presets() {
            return PlayerJigConfig.this.presets().trinkets;
        }
    }

    /** The lifecycle a player jig has unless its module sets another. */
    public static final class PlayerJigLifecycle {

        /** Ticks on, execution pulse off. A jig that saves or syncs turns the pulse on. */
        public static final JigPolicies.Lifecycle VALUE =
                JigPolicies.Lifecycle.defaults()
                        .withTick(true)
                        .withExecutionPulse(false);
    }
}
