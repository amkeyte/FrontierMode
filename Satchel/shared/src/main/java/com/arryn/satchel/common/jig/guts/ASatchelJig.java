package com.arryn.satchel.common.jig.guts;

import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.bundle.SatchelBundle;
import com.arryn.satchel.common.identity.BundleKey;
import com.arryn.satchel.common.identity.JigKey;
import com.arryn.satchel.common.jig.config.*;
import com.arryn.satchel.common.monitor.Monitor;
import com.arryn.satchel.common.monitor.MonitorHook;
import com.arryn.satchel.common.monitor.MonitorItem;
import com.arryn.satchel.common.util.out.OUT;
import com.arryn.satchel.common.util.schedule.SchedulerClock;

import java.util.Objects;
import java.util.Optional;

/**
 * Concrete base every real {@link SatchelJig} implementation extends -- {@code LevelJig},
 * {@code PlayerJig}, and {@code MobJig} all extend this directly rather than implementing
 * {@link SatchelJig} from scratch. Owns lifecycle dispatch ({@link #handleExecutionPulse},
 * {@link #onTick}, {@link #onLoad}, {@link #onUnload}) and delegates bundle access
 * ({@link #get}/{@link #ask}/{@link #getOrCreate}) to this jig's own {@link ScopeCoupler},
 * obtained via {@link #coupler()}.
 *
 * <p>
 * {@link #handleExecutionPulse} is where the real phase branching lives: a {@code NEW}
 * scope attempts readiness convergence ({@link #tryMarkScopeReady}) and, once accepted,
 * calls {@link #onLoad}; a {@code LOADED} scope runs {@link ScopeCoupler#onExecutionPulse}
 * if {@code participatesInExecutionPulse()} is set (off by default -- a jig needing
 * persistence flush or client sync must opt in independently of tick participation, since
 * both ride this pulse, not {@link #onTick}).
 */
@MonitorHook(why = "opens an item around a scope's load and unload")
public abstract class ASatchelJig<S extends SatchelScope>
        implements SatchelJig<S> {

    private JigKey<? extends SatchelJig<S>> key;

    // ------------------------------------------------------------
    // CONFIG (live category references only)
    // ------------------------------------------------------------

    private JigBindingConfig<?,?> binding;
    private JigExecutionConfig execution;
    private JigPoliciesConfig policies;
    private JigBundlesConfig<?> bundles;

    @Override
    public void installJigConfig(CompiledJigConfig config) {
        Objects.requireNonNull(config, "config");

        binding = config.binding();
        execution = config.execution();
        policies = config.policies();
        bundles = config.bundles();
    }

    /**
     * Checks that this jig's config is installed.
     *
     * @throws IllegalStateException if it is not
     */
    protected final void requireConfig() {
        if (binding == null) {
            throw new IllegalStateException(
                    "JigConfig not installed: " + debugName()
            );
        }
    }

    @Override public JigBindingConfig<?, ?> binding() { return binding; }
    @Override public JigExecutionConfig execution() { return execution; }
    @Override public JigPoliciesConfig policies() { return policies; }
    @Override public JigBundlesConfig<?> bundles() { return bundles; }

    /* ---------------------------------------------------------------------
     * Context helpers
     * ------------------------------------------------------------------ */

    /** Satchel constructs every jig itself, so a subclass needs a public constructor with no arguments. */
    public ASatchelJig() {
        OUT.TRACE().registerCaller(
                this,
                new SchedulerClock.AutoClock(),
                200L,
                "tryMarkScopeReady",
                "handleScopeTick");
    }

    public abstract Class<S> scopeType();

    private LogicalFoundation foundation() {
        return Satchel.require();
    }

    @Override
    public void installKey(JigKey<?> key) {
        Objects.requireNonNull(key, "key");
        if (this.key != null)
            throw new IllegalStateException("Cannot reinstall key");
        this.key = (JigKey<? extends SatchelJig<S>>) key;
    }

    @Override
    public JigKey<? extends SatchelJig<S>> jigKey() {
        if (key == null) {
            throw new IllegalStateException(
                    "Jig key accessed before installation"
            );
        }
        return key;
    }

    /** This jig's coupler, on the calling thread's side. */
    protected ScopeCoupler coupler() {
        return Satchel.require()
                .requireJigInfo(jigKey())
                .coupler();
    }

    /* ---------------------------------------------------------------------
     * Hub → Jig entrypoints
     * ------------------------------------------------------------------ */

    @Override
    public void onLoad(ScopeInfoImpl info) {
        Objects.requireNonNull(info, "info");
        requireConfig();

        Monitor monitor = foundation().monitor();
        MonitorItem item = info.jigInfo().item(JigInfo.Work.LOAD);
        monitor.open(item);
        coupler().onScopeLoad(info);
        foundation().scopeLifecycle().signalScopeLoaded(info);
        monitor.close(item);
    }

    @Override
    public void handleExecutionPulse(ScopeInfoImpl info) {
        Objects.requireNonNull(info, "info");
        requireConfig();

        @SuppressWarnings("unchecked")
        S scope = (S) info.scope();
        if (scope == null) return;

        if (policies().diagnostics().enableTracing()) {
            OUT.TRACE().log(
                    this,
                    ":execPulse" + info.debugName(),
                    "Handling Execution Pulse"
            );
        }

        // ---------------------------------------------------------
        // Phase 1: readiness convergence
        // ---------------------------------------------------------

        if (info.phase() == ScopeInfoImpl.Phase.NEW) {

            if (!tryMarkScopeReady(info)) {
                return;
            }

            onLoad(info);
            return;
        }

        // ---------------------------------------------------------
        // Phase 2: steady-state execution
        // ---------------------------------------------------------

        if (info.phase() != ScopeInfoImpl.Phase.LOADED) {
            return;
        }

        if (!execution().lifecycle().participatesInExecutionPulse()) {
            return;
        }

        coupler().onExecutionPulse(info);
    }

    @Override
    public void onTick(ScopeInfoImpl info) {
        Objects.requireNonNull(info, "info");
        requireConfig();

        if (!execution().lifecycle().participatesInTick()) {
            return;
        }

        if (policies().diagnostics().enableTracing()) {
            OUT.TRACE().log(
                    this,
                    "jigTick" + info.debugName(),
                    "Handling Jig Tick"
            );
        }

        coupler().onJigTick(info);
    }

    @Override
    public void onUnload(ScopeInfoImpl info) {
        Objects.requireNonNull(info, "info");
        requireConfig();

        Monitor monitor = foundation().monitor();
        MonitorItem item = info.jigInfo().item(JigInfo.Work.UNLOAD);
        monitor.open(item);
        foundation().scopeLifecycle().signalScopeUnloaded(info);
        coupler().onScopeUnload(info);
        monitor.close(item);
    }

    /* ---------------------------------------------------------------------
     * Bundle access
     * ------------------------------------------------------------------ */

    private ScopeInfoImpl requireInfo(SatchelScope scope) {
        return foundation().requireScopeInfo(jigKey(), scope);
    }

    @Override
    public <B extends SatchelBundle> B get(
            SatchelScope scope,
            BundleKey<B> key
    ) {
        return coupler().get(requireInfo(scope), key);
    }

    @Override
    public <B extends SatchelBundle> Optional<B> ask(
            SatchelScope scope,
            BundleKey<B> key
    ) {
        return coupler().ask(requireInfo(scope), key);
    }

    @Override
    public <B extends SatchelBundle> B getOrCreate(
            SatchelScope scope,
            BundleKey<B> key
    ) {
        return coupler().getOrCreate(requireInfo(scope), key);
    }

    /* ---------------------------------------------------------------------
     * Readiness routing
     * ------------------------------------------------------------------ */

    private boolean tryMarkScopeReady(ScopeInfo info) {

        if (info.isReady()) {
            return true;
        }

        boolean accepted = coupler().tryMarkReady(info);

        if (policies().diagnostics().enableTracing()) {
            if (accepted) {
                OUT.TRACE().log("[SatchelJig] Scope accepted readiness: " + info.debugName());
            } else {
                OUT.TRACE().log(
                        this,
                        "tryMarkScopeReady",
                        "Scope not ready yet (policy refused): "
                                + info.debugName()
                );
            }
        }

        return accepted;
    }

    /* ---------------------------------------------------------------------
     * Debug
     * ------------------------------------------------------------------ */

    /** The jig's class and which instance it is, for logs. */
    public String debugName() {
        return getClass().getSimpleName()
                + "@" + System.identityHashCode(this);
    }
}