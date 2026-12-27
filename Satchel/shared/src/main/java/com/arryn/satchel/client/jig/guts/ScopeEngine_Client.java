package com.arryn.satchel.client.jig.guts;

import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.bundle.Capability;
import com.arryn.satchel.common.bundle.LifecycleState;
import com.arryn.satchel.common.bundle.SatchelBundle;
import com.arryn.satchel.common.fixture.SatchelFixture;
import com.arryn.satchel.common.identity.BundleKey;
import com.arryn.satchel.common.jig.guts.*;
import com.arryn.satchel.common.net.ParcelInbox;
import com.arryn.satchel.common.net.S2cBundleParcel;
import com.arryn.satchel.common.persistence.NbtFixtureHydrationSource;
import com.arryn.satchel.common.jig.config.JigBundles;
import com.arryn.satchel.common.jig.config.*;
import com.arryn.satchel.common.monitor.Monitor;
import com.arryn.satchel.common.monitor.MonitorHook;
import com.arryn.satchel.common.monitor.MonitorItem;
import com.arryn.satchel.common.util.out.OUT;

import java.util.*;

/**
 * The client's engine: creates bundles, applies the parcels that arrive for them, and ticks them. It saves
 * nothing and sends nothing.
 */
@MonitorHook(why = "opens an item around each parcel a client reads")
public final class ScopeEngine_Client implements ScopeEngine {

    /** Made on the client's thread only. */
    public ScopeEngine_Client() {
        Satchel.requireClient();
    }

    private final Map<UUID, Map<BundleKey<?>, SatchelBundle>> active = new HashMap<>();

    private final Map<BundleKey<?>, JigBundles.BundleDecl<?, ?>> bundleDecls =
            new LinkedHashMap<>();

    private boolean schemaFrozen = false;

    private Map<BundleKey<?>, SatchelBundle> bundlesFor(ScopeInfoImpl info) {
        return active.computeIfAbsent(info.scopeId(), id -> new HashMap<>());
    }

    /* ------------------------------------------------------------
     * IJigConfigurable (mirrors ScopeEngine_Server)
     * --------------------------------------------------------- */

    private JigBindingConfig<?, ?> binding;
    private JigExecutionConfig execution;
    private JigPoliciesConfig policies;
    private JigBundlesConfig<?> configBundles;

    @Override
    public void installJigConfig(CompiledJigConfig config) {
        Objects.requireNonNull(config, "config");

        binding = config.binding();
        execution = config.execution();
        policies = config.policies();
        configBundles = config.bundles();
    }

    @Override
    public JigBindingConfig<?, ?> binding() { return binding; }

    @Override
    public JigExecutionConfig execution() { return execution; }

    @Override
    public JigPoliciesConfig policies() { return policies; }

    @Override
    public JigBundlesConfig<?> bundles() { return configBundles; }

    /* ------------------------------------------------------------
     * Bundle schema intake (mirrors ScopeEngine_Server)
     * --------------------------------------------------------- */

    @Override
    public void registerBundleSchema(JigBundles.Schema<?> schema) {
        Objects.requireNonNull(schema, "schema");

        if (schemaFrozen) {
            throw new IllegalStateException(
                    "Cannot register bundle schema after freeze"
            );
        }

        for (JigBundles.BundleDecl<?, ?> decl : schema.bundles()) {
            BundleKey<?> key = decl.key();

            if (bundleDecls.containsKey(key)) {
                throw new IllegalStateException(
                        "Duplicate BundleKey registered: " + key.name
                );
            }

            bundleDecls.put(key, decl);
        }
    }

    @Override
    public void freezeBundleSchema() {
        schemaFrozen = true;
    }



    @Override
    @SuppressWarnings("unchecked")
    public <B extends SatchelBundle> Optional<B> ask(ScopeInfoImpl info, BundleKey<B> key) {
        if (info == null || key == null) return Optional.empty();

        Map<BundleKey<?>, SatchelBundle> map = active.get(info.scopeId());
        if (map == null) return Optional.empty();

        return Optional.ofNullable((B) map.get(key));
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends SatchelBundle> T get(ScopeInfoImpl info, BundleKey<T> key) {
        Objects.requireNonNull(info, "info");
        Objects.requireNonNull(key, "key");

        Map<BundleKey<?>, SatchelBundle> map = active.get(info.scopeId());
        if (map == null) {
            // SatchelException.BundleNotFound, not IllegalStateException -- mirrors
            // ScopeEngine_Server.get() exactly. AScopeCoupler.getOrCreate() only catches
            // BundleNotFound to fall through to create(); throwing the wrong type here meant the
            // client-side fallback never engaged at all -- every "no bundle yet" case (the normal
            // first-render state, same as server's own hydrate-on-first-load) crashed the render
            // thread instead of transparently creating the bundle. See SAT_024.
            throw new SatchelException.BundleNotFound(
                    "No bundles registered for scope: " + info.debugName()
            );
        }

        SatchelBundle b = map.get(key);
        if (b == null) {
            throw new SatchelException.BundleNotFound(
                    "Bundle not present: scope=" + info.debugName() + " key=" + key.name
            );
        }

        return (T) b;
    }

    @Override
    public <T extends SatchelBundle> T create(ScopeInfoImpl info, BundleKey<T> key) {
        Satchel.requireClient();
        Objects.requireNonNull(info, "info");
        Objects.requireNonNull(key, "key");

        Optional<T> existing = ask(info, key);
        if (existing.isPresent()) return existing.get();

        @SuppressWarnings("unchecked")
        JigBundles.BundleDecl<SatchelScope, T> decl =
                (JigBundles.BundleDecl<SatchelScope, T>) bundleDecls.get(key);
        if (decl == null) {
            throw new IllegalStateException("No BundleDecl registered for " + key);
        }

        T bundle = Objects.requireNonNull(
                decl.factory().create(info.scope()),
                "Bundle factory returned null for " + key
        );

        OUT.TRACE().log("[engine] CLIENT Bundle Created: " + bundle.debugName());
        OUT.TRACE().log("         using " + key);
        OUT.TRACE().log("         in scopeInfo " + info.debugName());

        for (JigBundles.FixtureDecl<?> fixtureDecl : decl.fixtures()) {
            applyFixture(bundle, fixtureDecl);
        }

        // no-op on client
        bundle.attachSyncDelegate((scope, k, b) -> {});

        bundle.onCreated();
        bundlesFor(info).put(key, bundle);

        // SAT_053, open question 3 resolved 2026-09-13: on the client, PERSISTENCE and
        // NETWORKING collapse to the same operational question, because a client bundle has no
        // local read path at all -- "needs persistence" and "needs networking" both cash out
        // here to "needs a parcel." A bundle declaring neither has nothing to wait on and
        // promotes on the spot, the client-side mirror of ScopeEngine_Server.hydrateBundle()'s
        // own zero-capability fast path (and the literal SAT_049 fix, now applied to the side
        // that never got it). A bundle declaring either capability stays in CREATED here and
        // gets promoted later by applyIncomingParcels() below, when its first real parcel
        // actually lands -- onLoaded() still means "fields hold real values" for a networked
        // bundle, same as today; this is option (a) from SAT_053's open questions, not (b)'s
        // eventually-consistent-mirror alternative.
        if (bundle.required() == Capability.NONE) {
            bundle.onLoaded();
            Satchel.require().bundleLifecycle().signalBundleLoaded(info, bundle);
        }

        return bundle;
    }

    private <F extends SatchelFixture> void applyFixture(
            SatchelBundle bundle,
            JigBundles.FixtureDecl<F> decl
    ) {
        bundle.getOrCreateFixture(decl.key(), decl.factory()::create);
    }

    @Override
    public void onExecutionPulse(ScopeInfoImpl info) {
        Satchel.requireClient();
        if (info == null) return;

        // In this order, so a bundle made for its parcel has it applied in the same pulse.
        createBundlesWithWaitingParcels(info);
        applyIncomingParcels(info);

        Map<BundleKey<?>, SatchelBundle> map = active.get(info.scopeId());
        if (map == null || map.isEmpty()) return;

        for (BundleKey<?> key : List.copyOf(map.keySet())) {
            SatchelBundle bundle = map.get(key);
            if (bundle == null) continue;

            bundle.pulseSync(info);
            bundle.healthCheckPulse();

            if (bundle.isDirty()) {
                OUT.warn("[engine] CLIENT bundle became dirty (read-only violation): " + bundle.debugName());
                bundle.clearDirty();
            }
        }
    }

    /**
     * Creates each bundle this jig declares, and this scope does not hold, whose parcel is waiting. The
     * server's send is what makes a client bundle, so nothing on the client has to ask for one first, and a parcel
     * cannot sit in {@link ParcelInbox} for want of a reader. The coupler's create hooks apply: a bundle they refuse is
     * not made, its parcel stays, and the next pulse asks again. A bundle the server never sends is made only by a
     * {@code getOrCreate}, as before.
     */
    // see SAT_200
    private void createBundlesWithWaitingParcels(ScopeInfoImpl info) {
        for (BundleKey<?> key : bundleDecls.keySet()) {
            if (ask(info, key).isPresent()) continue;
            if (!ParcelInbox.holds(info.scopeId(), key.id)) continue;
            info.jigInfo().coupler().createIfAllowed(info, key);
        }
    }

    private void applyIncomingParcels(ScopeInfoImpl info) {
        Map<BundleKey<?>, SatchelBundle> map = active.get(info.scopeId());
        if (map == null || map.isEmpty()) {
            return; // IMPORTANT: don't drain yet
        }

        // Only this engine's own bundles: every jig on a level shares its scopeId but has its own
        // engine, so draining the whole scope starved every other synced jig (SAT_080).
        Set<UUID> ownedBundleIds = new HashSet<>();
        for (BundleKey<?> key : map.keySet()) ownedBundleIds.add(key.id);

        Collection<S2cBundleParcel> parcels =
                ParcelInbox.drainForScope(info.scopeId(), ownedBundleIds);
        if (parcels == null || parcels.isEmpty()) return;

        Monitor monitor = Satchel.require().monitor();
        MonitorItem read = info.jigInfo().item(JigInfo.Work.PARCEL);
        monitor.open(read);
        for (S2cBundleParcel parcel : parcels) {
            SatchelBundle bundle = findBundleById(map, parcel.bundleId());
            if (bundle == null) {
                OUT.TRACE().log("[engine] CLIENT dropped parcel for unknown bundleId=" + parcel.bundleId()
                        + " name=" + parcel.bundleName());
                continue;
            }

            boolean hydratedBefore = bundle.isHydrated();
            try {
                // hydrateAll() only fires once, ever -- its CREATED -> HYDRATED transition
                // throws on every subsequent call. Every parcel after the first for the same
                // bundle (i.e. every regular sync update once it's already LOADED/ACTIVE) needs
                // refreshFrom() instead, which applies the same data without touching lifecycle
                // state. Before this branch existed, every parcel past the first for a given
                // bundle logged "Operation not allowed in state ACTIVE (expected CREATED)" and
                // was silently dropped -- the client's fixture data was permanently stuck at
                // whatever the very first sync captured, regardless of how much real state
                // changed on the server afterward. See SAT_030.
                if (!hydratedBefore) {
                    bundle.hydrateAll(parcel.data());
                } else {
                    bundle.refreshFrom(new NbtFixtureHydrationSource(parcel.data()));
                }
            } catch (Throwable t) {
                OUT.error("[engine] CLIENT failed to apply parcel to " + bundle.debugName() + ": " + t);
                continue;
            }

            if (!hydratedBefore && bundle.isHydrated()) {
                bundle.onLoaded();
                Satchel.require().bundleLifecycle()
                        .signalBundleLoaded(info, bundle);
            }
        }
        monitor.close(read);
    }

    private static SatchelBundle findBundleById(Map<BundleKey<?>, SatchelBundle> map, UUID bundleId) {
        for (SatchelBundle b : map.values()) {
            if (b != null && b.key() != null && bundleId.equals(b.key().id)) {
                return b;
            }
        }
        return null;
    }

    @Override
    public void onJigTick(ScopeInfoImpl info) {
        Satchel.requireClient();
        if (info == null) return;

        Map<BundleKey<?>, SatchelBundle> map = active.get(info.scopeId());
        if (map == null || map.isEmpty()) return;

        for (BundleKey<?> key : List.copyOf(map.keySet())) {
            SatchelBundle bundle = map.get(key);
            // Same guard ScopeEngine_Server.onJigTick() already has. A freshly `create()`d
            // client bundle promotes straight to ACTIVE in create() if it declares no
            // capabilities (SAT_053); one that declares persistence and/or networking still sits
            // in CREATED until a server parcel arrives and applyIncomingParcels() drives it
            // through hydrateAll -> onLoaded -> ACTIVE, gated entirely on network sync timing,
            // not on a jig tick. Without this check, onJigTick() unconditionally called
            // bundle.onJigTick(), which hard-requires ACTIVE and throws otherwise -- crashed the
            // render thread on the very next client tick after any such bundle was created via
            // the getOrCreate() fallback, before its first parcel had a chance to arrive. See
            // SAT_025.
            if (bundle == null || bundle.lifeCycleState() != LifecycleState.ACTIVE) continue;

            bundle.onJigTick();
            Satchel.require().bundleLifecycle()
                    .signalBundleTick(info, bundle);
        }
    }

    @Override
    public void unload(ScopeInfoImpl info) {
        Satchel.requireClient();
        if (info == null) return;

        Map<BundleKey<?>, SatchelBundle> map = active.remove(info.scopeId());
        if (map == null || map.isEmpty()) return;

        for (SatchelBundle bundle : map.values()) {
            Satchel.require().bundleLifecycle()
                    .signalBundleUnloaded(info, bundle);
            bundle.onDestroyed();
        }
    }

    /** This engine's name, for log lines. */
    public String debugName() {
        return getClass().getSimpleName() + "@" + System.identityHashCode(this);
    }
}
