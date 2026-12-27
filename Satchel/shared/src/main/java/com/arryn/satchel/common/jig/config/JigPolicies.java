package com.arryn.satchel.common.jig.config;

/**
 * Container for the declarative policy records a {@link JigPoliciesConfig} exposes per
 * category -- {@link Lifecycle}, {@link Readiness}, {@link Sync}, {@link Persistence},
 * {@link Errors}, {@link Diagnostics}, {@link Capabilities} -- plus the small enums those
 * records are built from.
 *
 * <p>
 * These records describe constraints and guarantees a jig author declares, not behavior the
 * records themselves implement. Whether a given field actually changes engine behavior depends
 * entirely on whether something downstream reads it -- and for most of them, nothing does.
 * Each record's own javadoc below says exactly which of its fields are read today and which
 * are declared but inert, so a consumer setting a field can tell whether they're describing
 * real behavior or writing down an intention nothing enforces yet.
 */
// see SAT_054
public final class JigPolicies {

    private JigPolicies() {}

    // ───────────────── enums ─────────────────

    /** When a declared fixture is made. Nothing reads this: a fixture is always made with its bundle. */
    public enum CreatePolicy {
        /** With its bundle. */
        ALWAYS,
        /** When it is first asked for. */
        ON_DEMAND,
        /** Never by Satchel. */
        NEVER
    }

    /** Which side or sides something applies to. */
    public enum SideApplicability {
        /** The client only. */
        CLIENT,
        /** The server only. */
        SERVER,
        /** Both, each side with its own. */
        BOTH
    }

    /** When a scope may be used. */
    public enum ReadinessMode {
        /** As soon as it exists. */
        IMMEDIATE,
        /** Once it has loaded. */
        DEFERRED
    }

    //reserved as future for when client networking requests are built out.
    /**
     * Which way a bundle's data syncs. Nothing reads this: what a bundle declares and what its jig allows
     * decide it.
     */
    public enum SyncMode {
        /** Not at all. */
        NONE,
        /** From the server to its clients. */
        SERVER_TO_CLIENT
    }

    /** When a changed bundle is saved. {@code forceWriteToDisk()} saves it at once, whatever this says. */
    public enum FlushPolicy {
        /** Never by itself. */
        NONE,
        /** On the jig's next execution pulse, and when its scope unloads. */
        EXECUTION_PULSE,
        /** Only when its scope unloads. */
        UNLOAD
    }

    /** What to do when a bundle that is saved has no saved data, as when it is first made in a world. */
    public enum MissingDataPolicy {
        /** Leave its fixtures as they were made, and say nothing. */
        IGNORE,
        /** Leave its fixtures as they were made, and log a warning. */
        WARN,
        /** Throw {@code SatchelException.AccessFailed}. */
        ERROR
    }

    /** How a failure is answered, for {@link Errors}. Nothing reads this. */
    public enum ViolationPolicy {
        /** Throw an exception. */
        THROW,
        /** Log a warning and go on. */
        WARN,
        /** Go on and say nothing. */
        IGNORE
    }

    // ───────────────── records ─────────────────

    /**
     * When this jig's execution engine calls in. {@code participatesInTick} and
     * {@code participatesInExecutionPulse} are read by the jig/engine machinery to decide whether
     * to fire the per-tick and execution-pulse callbacks; {@code participatesInLoad} and
     * {@code participatesInUnload} are declared but read by nothing. The two that are read are
     * independent flags on two different clocks, not synonyms -- a jig set to tick-only stays
     * invisible to anything gated on execution-pulse participation.
     */
    // see SAT_054, RM_SAT_013
    public record Lifecycle(
            boolean participatesInLoad,
            boolean participatesInUnload,
            boolean participatesInTick,
            boolean participatesInExecutionPulse
    ) {
        /** Load and unload on, ticks and the execution pulse off. */
        public static Lifecycle defaults() {
            return new Lifecycle(true, true, false, false);
        }

        /** A copy with {@code participatesInLoad} set to {@code v}. */
        public Lifecycle withLoad(boolean v) {
            return new Lifecycle(
                    v,
                    participatesInUnload,
                    participatesInTick,
                    participatesInExecutionPulse
            );
        }

        /** A copy with {@code participatesInUnload} set to {@code v}. */
        public Lifecycle withUnload(boolean v) {
            return new Lifecycle(
                    participatesInLoad,
                    v,
                    participatesInTick,
                    participatesInExecutionPulse
            );
        }

        /** A copy with {@code participatesInTick} set to {@code v}. */
        public Lifecycle withTick(boolean v) {
            return new Lifecycle(
                    participatesInLoad,
                    participatesInUnload,
                    v,
                    participatesInExecutionPulse
            );
        }

        /** A copy with {@code participatesInExecutionPulse} set to {@code v}. */
        public Lifecycle withExecutionPulse(boolean v) {
            return new Lifecycle(
                    participatesInLoad,
                    participatesInUnload,
                    participatesInTick,
                    v
            );
        }
    }


    /**
     * Declares when a scope is considered "ready" and what's allowed to happen before it
     * is. Real, but mostly unwired today: only {@link #mode()} is actually read
     * ({@code AScopeCoupler}, {@code ScopeInfo}). The other five fields --
     * {@code requiresReadyForAccess/Create/Tick/Sync}, {@code allowPreReadyBundles},
     * {@code allowPreReadyAccess} -- are declared here and carried through config, but
     * nothing in either repo currently reads them; they describe the shape a real
     * coupler-readiness gate would need, not behavior that exists yet. This is the
     * config-side half of the same gap {@link com.arryn.satchel.common.jig.guts.ScopeCoupler}'s
     * before/after hooks are the code-side half of -- see that interface's javadoc for the
     * concrete example (a future {@code BossMobScopeCoupler} answering "is this mob
     * actually materialized," not just "does the entity resolve").
     */
    // see SAT_054
    public record Readiness(
            ReadinessMode mode,
            boolean requiresReadyForAccess,
            boolean requiresReadyForCreate,
            boolean requiresReadyForTick,
            boolean requiresReadyForSync,
            boolean allowPreReadyBundles,
            boolean allowPreReadyAccess
    ) {
        /** Ready at once ({@code IMMEDIATE}), with nothing held back before it. */
        public static Readiness defaults() {
            return new Readiness(
                    ReadinessMode.IMMEDIATE,
                    false, false, false, false,
                    true, true
            );
        }
    }

    /**
     * Declares how a bundle's data is expected to synchronize to clients -- mode, interval,
     * dirty/tick-triggered sync, tolerance for unknown or out-of-order data. Fully declarative:
     * nothing reads any of these six fields. The server-to-client sync path that exists today
     * (bundle parcels, {@code SatchelBundle#pulseSync}) runs unconditionally rather than being
     * driven by this record. Setting these fields records intent for a future sync engine, not a
     * lever that changes behavior right now.
     */
    // see SAT_054
    public record Sync(
            SyncMode mode,
            Integer intervalTicks,
            boolean syncOnDirty,
            boolean syncOnTick,
            boolean tolerateUnknownBundles,
            boolean tolerateOutOfOrder
    ) {
        /** No sync mode and no interval, with unknown and out-of-order data tolerated. */
        public static Sync defaults() {
            return new Sync(
                    SyncMode.NONE,
                    null,
                    false,
                    false,
                    true,
                    true
            );
        }
    }

    /**
     * Declares whether a bundle persists and how. All three fields are read: {@link #persistent()} by
     * {@code JigConfigValidator}'s cross-check against a bundle's {@code Capability.PERSISTENCE},
     * {@link #flushOn()} by {@code ScopeEngine_Server#flushIfDirty} (when a dirty bundle is written), and
     * {@link #missingPolicy()} by {@code ScopeEngine_Server#hydrateBundle} (what to do when there is no
     * saved data yet).
     */
    // see SAT_053
    public record Persistence(
            boolean persistent,
            FlushPolicy flushOn,
            MissingDataPolicy missingPolicy
    ) {
        /** Not saved, never flushed, and missing data ignored. */
        public static Persistence defaults() {
            return new Persistence(false, FlushPolicy.NONE, MissingDataPolicy.IGNORE);
        }
    }

    /**
     * Declares how each failure mode (access violation, missing bundle, hydration failure, sync
     * failure) should be handled -- throw, warn, or ignore. Fully declarative: nothing reads any
     * of these four fields. Actual failure handling for each of these cases is hardcoded at its
     * respective call site today, independent of whatever this record says.
     */
    // see SAT_054
    public record Errors(
            ViolationPolicy onAccessViolation,
            ViolationPolicy onMissingBundle,
            ViolationPolicy onHydrationFailure,
            ViolationPolicy onSyncFailure
    ) {
        /** An access violation throws, a missing bundle is ignored, and a failed hydration or sync warns. */
        public static Errors defaults() {
            return new Errors(
                    ViolationPolicy.THROW,
                    ViolationPolicy.IGNORE,
                    ViolationPolicy.WARN,
                    ViolationPolicy.WARN
            );
        }
    }

    /**
     * What THIS JIG declares supported/allowed, not what any particular bundle needs -- that's
     * {@link com.arryn.satchel.common.bundle.SatchelBundle#required()}, a separate,
     * bundle-author-owned declaration. A bundle whose {@code required()} claims a capability this
     * jig doesn't allow here is a real wiring mistake between the bundle author and the jig
     * author; the engine throws rather than silently skipping (see
     * ScopeEngine_Server#resolveServerLevel). Field names deliberately read as "allows", not
     * "requires": what a bundle requires is the bundle's to say, and one needing neither
     * capability leaves {@code CREATED} whatever this record holds.
     */
    // see SAT_053
    public record Capabilities(
            boolean allowsPersistence,
            boolean allowsNetworking,
            boolean allowsClock
    ) {
        /** Allows nothing: a jig whose bundles are saved or synced has to say so. */
        public static Capabilities defaults() {
            return new Capabilities(false, false, false);
        }
    }

    /**
     * Declares tracing/metrics/lifecycle-event verbosity for a jig. Partially wired:
     * {@link #enableTracing()} is read (three call sites in {@code ASatchelJig}, each just
     * guarding a trace log). {@link #emitLifecycleEvents()} and {@link #emitMetrics()} are
     * declared but read by nothing -- no lifecycle-event or metrics emission is currently gated on
     * either flag.
     */
    // see SAT_054
    public record Diagnostics(
            boolean enableTracing,
            boolean emitLifecycleEvents,
            boolean emitMetrics
    ) {
        /** Everything off. */
        public static Diagnostics defaults() {
            return new Diagnostics(false, false, false);
        }
    }
}
