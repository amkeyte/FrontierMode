package com.arryn.satchel.common.tracking;

import com.arryn.satchel.common.config.SatchelConfig;
import com.arryn.satchel.common.identity.WorldIdentityContext;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * SAT_039/SAT_040/SAT_060 -- the permanent home for every run-monitoring / self-verification
 * module Satchel owns, not a single-purpose test: an automatic, silent-on-pass, loud-on-fail
 * regression backstop proving each jig kind's teardown only ever happens for a reason its own
 * contract actually allows. Split by jig kind across four files (SAT_060, once this file grew
 * too large to safely edit as one piece) -- {@link MobHealthCheck}, {@link LevelHealthCheck},
 * and {@link PlayerHealthCheck} each own one jig kind's keys, registration, and event handlers;
 * this file holds only what's genuinely shared across all three and what code outside this
 * package actually calls: {@link #init()}, the {@link #watch}/{@link #unwatch}/{@link
 * #currentInterests} surface {@code MobTrackCommands} uses, and the {@link
 * #defer}/{@link #pumpPendingHealthChecks} deferred-check queue {@code
 * LevelHealthCheck}/{@code PlayerHealthCheck} enqueue onto and {@code ServerLifecycle} drains.
 * Same package, same conceptual "one home" as before the split -- just not one literal file.
 *
 * <p><b>MobJig, LevelJig, and PlayerJig are not the same shape underneath, and their checks
 * aren't copy-pasted from one another.</b> MobJig's teardown has two triggers -- the leave event
 * unloads most scopes, and a per-tick backstop unloads a scope whose mob has been removed -- so a
 * scope can outlive its mob if both miss it, which is exactly the kind of failure that can go
 * unseen (RM_SAT_022's whole premise). LevelJig and PlayerJig's teardown is <i>authoritative</i>
 * -- {@code
 * ServerLifecycle}/{@code ClientLifecycle} call {@code tryRemoveSource} from exactly one
 * real Forge event each ({@code LevelEvent.Unload}, {@code PlayerLoggedOutEvent}), never inferred.
 * So their violation checks aren't "is the backing thing still there" (Mob's shape) but "did
 * teardown get triggered while the backing thing is still demonstrably live" -- catching a future
 * regression that calls {@code tryRemoveSource} from the wrong place. See each file's own
 * violation-check javadoc for the reasoning specific to that jig kind.
 *
 * <p><b>Shape: a live-run monitor, not a build-time (JUnit/GameTest) test.</b> Project owner's
 * explicit call: what's wanted is a permanent, in-repo "SatchelHealth" module that proves a
 * major service each jig kind provides hasn't broken, checked every time someone actually runs a
 * client/server, not gated behind {@code gradle test}. That trades CI-style gating (nothing stops
 * a broken commit from landing unnoticed if nobody runs the client that session) for reaching
 * something JUnit-without-Forge fundamentally can't: a live entity resolution path.
 *
 * <p><b>Known limitation, LevelJig:</b> the violation check only runs server-side, using {@code
 * MinecraftServer#getLevel} to ask whether the dimension is still actively registered. There's no
 * client-side equivalent here -- the only clean signal would be {@code
 * Minecraft.getInstance().level}, and per this project's Forge Integration & Sidedness Contract,
 * {@code ClientLifecycle} and {@code ClientForgeEgress} are the only classes meant to touch client-engine state directly; adding
 * that reference here would break that boundary for a check whose value hasn't been weighed
 * against the cost. {@code LevelJig}'s config is still widened to {@code BOTH}, so the client-side
 * load/tick/unload path is genuinely exercised -- an exception anywhere in it still crashes loudly
 * -- just not this specific violation check.
 *
 * <p><b>A violation is logged and the run carries on</b> ({@link #violation}): SatchelHealth is the
 * exception to Satchel's crash policy, so one run can show several errors, and it finds and reports
 * them itself with no code inside Satchel. An exception Satchel throws through a probe is not a
 * violation and still crashes. The switch is {@link
 * SatchelConfig#HEALTH_ENABLED} (SAT_060): {@code false} means {@link
 * #init()} registers none of the three jig configs, so no tracker bundle, no violation check,
 * and no synthetic exercise of any kind runs at all. Intended for a release/production profile,
 * or whenever this module's synthetic activity is unwanted -- there is no finer-grained
 * per-check gate, on purpose; this is an all-or-nothing switch.
 */
public final class SatchelHealth {

    private SatchelHealth() {
    }

    // =================================================================
    // Per-world state. Everything this module holds that belongs to one running world lives in a
    // HealthState, found by the world's identity token (WorldIdentityContext -- side-bound, so
    // this stays common code with no server type in it), and is dropped when that server stops:
    // an integrated server restarts inside one JVM, so state kept anywhere longer-lived is
    // inherited by the next one. This map is the one anchor.
    // =================================================================

    private static final Map<UUID, HealthState> STATES = new ConcurrentHashMap<>();

    /**
     * The state of the world the calling thread's side is in, if it has any yet.
     */
    static Optional<HealthState> existing() {
        return WorldIdentityContext.current().map(STATES::get);
    }

    /**
     * The state of the world the calling thread's side is in, created on first use.
     *
     * @throws IllegalStateException before that side has a world identity -- a caller on a bound
     *         thread with a world loaded always has one
     */
    static HealthState state() {
        UUID world = WorldIdentityContext.current().orElseThrow(() -> new IllegalStateException(
                "SatchelHealth state requested before the world identity token is bound"));
        return STATES.computeIfAbsent(world, k -> new HealthState());
    }

    /**
     * Called before a server creates any level. Only one server runs per JVM, so anything still
     * held is the leftover of one that ended without a stop event (a crash). The trades counts are not
     * cleared here: the loader may have posted the trades event already ({@link RealEventTally}).
     */
    public static void onServerAboutToStart() {
        STATES.clear();
        RealEventTally.resetForServerStart();

        // If an earlier server ran and stopped in this JVM, nothing of its mob scopes or interest may
        // have carried over.
        MobHealthCheck.checkNothingCarriedOver();
    }

    /**
     * Called as a server's first level begins to load, before any level exists and before anything is bound: reads
     * the probe on what the loader posted before the first level. Called for every level the server loads; the
     * probe reads once per server.
     */
    public static void onServerFirstLevelLoad() {
        RealEventHealthCheck.onServerFirstLevel();
    }

    /**
     * Called after a server's last level has unloaded: drops its state, including any deferred
     * check its shutdown queued that can never be pumped now.
     */
    public static void onServerStopped() {
        STATES.clear();
        RealEventTally.reset();
    }

    /**
     * True the first time {@code key} is offered in this world, on either side: an integrated server's
     * client and server share one world identity, so a key that is per side names the side.
     */
    public static boolean firstTime(String key) {
        return state().logged.add(key);
    }

    /**
     * Logs {@code message} at INFO once per world for {@code key}: the one line a probe prints per
     * side. Include the side in the key.
     */
    public static void logOnce(String key, String message) {
        if (firstTime(key)) OUT.info(message);
    }

    // =================================================================
    // The health mob jig -- what /satchel mobtrack drives
    // =================================================================

    /**
     * The key of SatchelHealth's mob jig, for the command surface.
     */
    public static com.arryn.satchel.common.identity.JigKey<com.arryn.satchel.common.jig.mob.MobJig> mobJigKey() {
        return MobHealthCheck.MOB_JIG;
    }

    // =================================================================
    // The canary
    // =================================================================

    /**
     * This side's canary, once it has one: the server's is the mob it spawned, a client's is the one
     * the synced canary fixture names.
     */
    public static Optional<UUID> canaryUuid() {
        return existing().map(state -> state.canaryUuid);
    }

    // =================================================================
    // Violations -- logged at ERROR and the run carries on, in every run.
    // =================================================================

    /**
     * Reports a broken invariant: logs {@code message} at ERROR and returns. The run goes on, so one run
     * can show several violations (grep for {@code VIOLATION}). A probe that cannot continue after one
     * ends its own run.
     */
    public static void violation(String message) {
        OUT.error(message);
    }

    // =================================================================
    // Registration
    // =================================================================

    public static void init() {
        if (!SatchelConfig.HEALTH_ENABLED.get()) {
            OUT.info("SatchelHealth disabled via config (healthEnabled=false) -- not registering.");
            return;
        }

        OUT.info(
                "SatchelHealth Initializing (SAT_039/SAT_040/SAT_060 -- MobJig [BOTH], LevelJig "
                        + "[BOTH], PlayerJig [SERVER])"
        );

        MobHealthCheck.register();
        MobJoinHealthCheck.register();
        MobDataHealthCheck.register();
        LevelHealthCheck.register();
        PlayerHealthCheck.register();
        TrinketHealthCheck.register();
        HostHealthCheck.register();
        HostOrderHealthCheck.register();
        PlayerLifeHealthCheck.register();
        RegistrationHealthCheck.register();
        ModuleEventHealthCheck.register();
        HotEventHealthCheck.register();
        CanaryEventHealthCheck.register();
        RealEventHealthCheck.register();
        InterestHealthCheck.register();
        MobDespawnHealthCheck.register();
        MonitorHealthCheck.register();
    }

    // =================================================================
    // Deferred violation checks -- LevelHealthCheck/PlayerHealthCheck defer onto the server's
    // HealthState from their own onXScopeUnloaded handlers; drained once per real server tick from
    // ServerLifecycle#tick, a genuinely later call chain than the one that queued
    // each check. Plain ArrayDeque, not a concurrent collection: every defer happens from a Forge
    // event fired on the server thread, and the only drain point also runs on the server thread.
    // =================================================================

    static void defer(Runnable check) {
        state().pendingChecks.add(check);
    }

    /**
     * Called once per server tick by {@code ServerLifecycle#tick}. Drains and runs
     * every check queued since the last pump. Drains the whole queue every call rather than just
     * the head -- these checks are cheap (a single map/list lookup each) and there's no reason to
     * spread them across multiple ticks.
     */
    public static void pumpPendingHealthChecks() {
        existing().ifPresent(state -> {
            Runnable check;
            while ((check = state.pendingChecks.poll()) != null) {
                check.run();
            }
        });
    }
}
