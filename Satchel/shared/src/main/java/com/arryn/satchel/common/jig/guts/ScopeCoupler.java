package com.arryn.satchel.common.jig.guts;

import com.arryn.satchel.common.bundle.SatchelBundle;
import com.arryn.satchel.common.identity.BundleKey;
import com.arryn.satchel.common.jig.config.JigPolicies;

import com.arryn.satchel.common.trinket.Ticking;
import com.arryn.satchel.common.trinket.Trinket;
import com.arryn.satchel.common.trinket.TrinketSet;
import net.minecraft.world.entity.player.Player;

import java.util.List;
import java.util.Optional;

/**
 * Per-scope facade a jig's consumers actually call through -- bundle access/creation,
 * lifecycle forwarding from the engine, and scope-readiness. One instance exists per jig
 * kind ({@code LevelScopeCoupler}, {@code MobScopeCoupler}, {@code PlayerScopeCoupler}),
 * not per scope instance.
 *
 * <p>
 * The coupler owns scope-readiness, a different axis on a different clock than a bundle's own
 * lifecycle state machine -- a scope can be gate-able independently of whether any one of its
 * bundles has loaded (a future BlockJig's chunk actually loaded vs. ticket-requested; a future
 * {@code BossMobScopeCoupler} answering "is this mob actually materialized," not just "does
 * the entity resolve"). {@link AScopeCoupler} supplies no hook: a coupler implements every
 * hook below, and {@link #markReady}, so what it gates is stated and never inherited. A module
 * supplies its own through {@code JigBindingConfig#couplerType}. The three couplers Satchel
 * supplies implement each hook as a pass-through and are the worked example; none of them
 * gates anything yet.
 */
// see SAT_053
public interface ScopeCoupler extends IJigConfigurable {

    /**
     * Get a bundle that must already exist, running {@link #beforeAccess}/{@link
     * #afterAccess} around the engine lookup. Throws {@code SatchelException
     * .BundleNotFound} if the bundle hasn't been created yet for this scope -- see
     * {@link #getOrCreate} for the create-on-demand variant.
     */
    <B extends SatchelBundle> B get(
            ScopeInfoImpl info,
            BundleKey<B> key
    );


    /**
     * Non-throwing variant of {@link #get} -- an empty {@code Optional} instead of a
     * thrown exception, both when the bundle doesn't exist yet and when a hook denies
     * access.
     */
    <B extends SatchelBundle> Optional<B> ask(
            ScopeInfoImpl info,
            BundleKey<B> key
    );

    /**
     * Get a bundle, creating it via {@link #beforeCreate}/{@link #afterCreate} if it
     * doesn't exist yet for this scope. The common entry point for "first access to this
     * scope's bundle, whichever comes first."
     */
    <B extends SatchelBundle> B getOrCreate(
            ScopeInfoImpl info,
            BundleKey<B> key
    );

    /**
     * Creates the bundle if the create hooks allow it, and answers empty, throwing nothing, if they do not. The client
     * engine calls it for a bundle it does not hold whose parcel has arrived, so a gate can hold the bundle
     * back and the engine asks again on a later pulse. The access hooks do not run, since nothing is handed to a
     * reader.
     */
    // see SAT_200
    <B extends SatchelBundle> Optional<B> createIfAllowed(
            ScopeInfoImpl info,
            BundleKey<B> key
    );


    /**
     * Coupler-level readiness check/latch -- meant to inspect external state (a player's network
     * sync state, a chunk's load state, a boss mob's materialization) and flip this scope ready if
     * that state now allows it. Distinct from {@link JigPolicies.Readiness#mode()}, which only
     * selects IMMEDIATE vs. DEFERRED; this is the hook a DEFERRED coupler would actually
     * implement. {@link AScopeCoupler} has no default body for this one (every concrete coupler
     * must supply it), but every coupler Satchel supplies runs IMMEDIATE mode, so none of them
     * gives it real logic.
     */
    // see SAT_053
    boolean markReady(ScopeInfo info);

    /**
     * Attempt to mark this scope ready if it isn't already.
     * @return true if the scope is ready -- either it already was, or {@link #markReady}
     *     just succeeded. False otherwise.
     */
    boolean tryMarkReady(ScopeInfo info);

    /**
     * Whether this scope is currently ready, per {@link JigPolicies.Readiness#mode()}:
     * IMMEDIATE always returns true, DEFERRED delegates to {@link ScopeInfoImpl#isReady()}.
     */
    boolean isReady(ScopeInfo info);


    /**
     * Checks that a scope may be used now.
     *
     * @param key the bundle being asked for, for the message
     * @throws SatchelException.AccessFailed if the scope is not ready
     */
    void requireReady(ScopeInfo info, BundleKey<?> key);


    /**
     * Verdict returned by the before/after access and create hooks below. {@link #DENY}
     * turns the corresponding operation into a thrown {@code SatchelException
     * .AccessDenied} (or, for {@link #ask}, an empty {@code Optional}).
     */
    enum AccessDecision {
        /** Let it go ahead. */
        ALLOW,
        /** Refuse it. */
        DENY
    }

    /** The scope is loading: creates and attaches its Trinkets. */
    void onScopeLoad(ScopeInfoImpl info);

    /** Saves and syncs the scope's bundles, if the jig takes part in the execution pulse. */
    void onExecutionPulse(ScopeInfoImpl info);

    /** Ticks the scope's bundles, if the jig takes part in the tick. */
    void onJigTick(ScopeInfoImpl info);

    /** The scope is unloading: detaches its Trinkets and unloads its bundles. */
    void onScopeUnload(ScopeInfoImpl info);

    /**
     * Sends this scope's networked bundles to one player, who has just joined its audience.
     * Forwarded to the engine; a client's does nothing.
     */
    // see SAT_144
    default void pushTo(ScopeInfoImpl info, Player player) {
    }

    /**
     * Called immediately before the engine's per-jig-tick pass for this scope, only when
     * {@link JigPolicies.Lifecycle#participatesInTick()} is set.
     */
    void beforeTick(ScopeInfo info);

    /**
     * Called immediately after the engine's per-jig-tick pass for this scope, under the same
     * condition as {@link #beforeTick}.
     */
    void afterTick(ScopeInfo info);

    /**
     * Called immediately before the engine unloads this scope's bundles.
     */
    void beforeUnload(ScopeInfo info);

    /**
     * Called immediately after the engine unloads this scope's bundles.
     */
    void afterUnload(ScopeInfo info);

    /**
     * Called before a bundle read via {@link #get}/{@link #ask}. Returning {@link
     * AccessDecision#DENY} refuses the read. A real candidate: a scope-level access gate
     * independent of any one bundle's own data (refusing all access while a boss mob's
     * scope is mid-materialization, say). A coupler that gates nothing returns {@link
     * AccessDecision#ALLOW}.
     */
    ScopeCoupler.AccessDecision beforeAccess(ScopeInfo info, BundleKey<?> key);

    /**
     * Called after a bundle read succeeds, with the resolved bundle in hand. Returning
     * {@link AccessDecision#DENY} invalidates the read after the fact.
     */
    ScopeCoupler.AccessDecision  afterAccess(ScopeInfo info, BundleKey<?> key, SatchelBundle bundle);

    /**
     * Called before a bundle is created via {@link #getOrCreate}. Same shape as {@link
     * #beforeAccess}.
     */
    ScopeCoupler.AccessDecision beforeCreate(ScopeInfo info, BundleKey<?> key);

    /**
     * Called after a bundle is created, with the new bundle in hand, before {@link
     * #afterAccess} runs on that same bundle. Same shape as {@link #beforeAccess}.
     */
    ScopeCoupler.AccessDecision  afterCreate(ScopeInfo info, BundleKey<?> key, SatchelBundle bundle);

    /** Gives the coupler its engine. Satchel calls this once, when it creates the coupler. */
    void installEngine(ScopeEngine engine);

    /**
     * Whether this jig's config declares a Trinket of exactly {@code type}.
     */
    boolean declaresTrinket(Class<? extends Trinket> type);

    /**
     * The scope's Trinket of {@code type}: empty while the scope isn't ready or its Trinkets aren't
     * attached yet ("standby, don't crash").
     *
     * @throws SatchelException.Generic if this jig doesn't declare {@code type} -- a programming error
     */
    <T extends Trinket> Optional<T> trinket(ScopeInfoImpl info, Class<T> type);

    /**
     * Every Trinket this scope currently holds, with its {@code order}, in declaration order; empty
     * if none attached. Not readiness-gated: this is the view {@code /satchel trinkets} prints.
     */
    List<TrinketSet.Slot> trinkets(ScopeInfo info);

    /**
     * Runs {@code trinket}'s {@code onTickBefore} for this scope, if it may run: the jig participates
     * in tick, the scope is ready under this coupler, and the Trinket's own {@link Trinket#isReady}
     * is true. Otherwise a no-op. Called from the foundation's global Trinket list, not from the
     * coupler's own tick.
     */
    void tickTrinketBefore(ScopeInfoImpl info, Ticking trinket);

    /**
     * The after-step counterpart of {@link #tickTrinketBefore}.
     */
    void tickTrinketAfter(ScopeInfoImpl info, Ticking trinket);
}
