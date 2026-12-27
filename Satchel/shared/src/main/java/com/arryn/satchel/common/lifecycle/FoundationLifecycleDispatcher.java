package com.arryn.satchel.common.lifecycle;

import com.arryn.satchel.common.jig.guts.LogicalFoundation;
import com.arryn.satchel.common.jig.guts.JigInfo;
import com.arryn.satchel.common.jig.guts.ScopeInfoImpl;
import com.arryn.satchel.common.monitor.Monitor;
import com.arryn.satchel.common.monitor.MonitorHook;
import com.arryn.satchel.common.monitor.MonitorItem;
import com.arryn.satchel.common.trinket.TrinketTick;

import java.util.Objects;

/**
 * Controls the lifecycle of a {@link LogicalFoundation}.
 *
 * <p>
 * Answers the question:
 * "Is Satchel operational on this logical side?"
 *
 * <p>
 * Lifecycle is derived, not commanded.
 *
 * <pre>
 *   NEW ──► STARTED ──► STOPPED
 * </pre>
 *
 * <p>
 * Transitions occur during {@link #pulse()} based on observable conditions.
 */
@MonitorHook(why = "opens an item around each jig's upkeep and execution pulse")
public final class FoundationLifecycleDispatcher {

    private final LogicalFoundation foundation;

    private Phase phase = Phase.NEW;

    /** Drives {@code foundation}, which starts out new. */
    public FoundationLifecycleDispatcher(LogicalFoundation foundation) {
        this.foundation = Objects.requireNonNull(foundation, "foundation");
    }

    /* =============================================================
     * Execution driver
     * ========================================================== */

    /**
     * Called once per execution pulse.
     * <p>
     * This method is responsible for detecting lifecycle transitions
     * and emitting events exactly once per edge.
     */
    public void pulse() {

        // NEW → STARTED
        if (phase == Phase.NEW) {
            if (canStart()) {
                phase = Phase.STARTED;
                foundation.eventBus()
                        .post(new SatchelEvent.Started(foundation.side()));
            }
            return;
        }

        // STARTED → STOPPED
        if (phase == Phase.STARTED) {

            // The tick in three steps. One snapshot of the global Trinket list serves the first and
            // the last, so a Trinket attached or detached during the middle one changes the next
            // tick's list, not this one's.
            TrinketTick.Snapshot trinkets = foundation.trinketTick().begin();

            // 1. Before: every Trinket's onTickBefore, in sorted order.
            trinkets.runBefore();

            // 2. Internal walk. jigInfos() is registration order, so the walk is the same on every
            // run. All internal work finishes before any Trinket runs its after step.
            Monitor monitor = foundation.monitor();
            for (var jInfo:foundation.jigInfos()){
                MonitorItem upkeep = jInfo.item(JigInfo.Work.UPKEEP);
                MonitorItem pulse = jInfo.item(JigInfo.Work.PULSE);

                // RM_SAT_021: scope reconciliation, ahead of the per-ScopeInfo walk
                // below. No-op for every jig kind except MobJig -- see SatchelJig.reconcile's
                // docs.
                monitor.open(upkeep);
                jInfo.jig.reconcile(jInfo);
                monitor.close(upkeep);

                for (ScopeInfoImpl sInfo : jInfo.scopeInfos()) {
                    monitor.open(pulse);
                    jInfo.jig.handleExecutionPulse(sInfo);
                    monitor.close(pulse);
                    monitor.open(upkeep);
                    jInfo.jig.onTick(sInfo);
                    monitor.close(upkeep);
                }
            }

            // 3. After: every Trinket's onTickAfter, in sorted order. Module logic runs here.
            trinkets.runAfter();


            if (shouldStop()) {
                for (var jInfo:foundation.jigInfos()){
                    for (ScopeInfoImpl sInfo : jInfo.scopeInfos()) {
                        jInfo.jig.onUnload(sInfo);
                    }
                }
                foundation.eventBus()
                        .post(new SatchelEvent.Stopped(foundation.side()));
                phase = Phase.STOPPED;
            }
        }
    }

    /* =============================================================
     * Transition conditions
     * ========================================================== */

    /**
     * Determines whether the foundation is ready to start.
     * <p>
     * This should reflect "Satchel is operational", not "Satchel exists".
     */
    private boolean canStart() {
        // Event bus + scopeInfo lifecycle must be installed
        return foundation.eventBus() != null
                && foundation.scopeLifecycle() != null;
    }

    /**
     * Determines whether the foundation should stop.
     * <p>
     * Default: never auto-stop.
     * (Ingress teardown or JVM shutdown may extend this later.)
     */
    private boolean shouldStop() {
        return false;
    }

    /* =============================================================
     * State queries
     * ========================================================== */

    /** Whether the foundation has started and not stopped. */
    public boolean isStarted() {
        return phase == Phase.STARTED;
    }

    /** Whether the foundation has stopped. Nothing stops one, so this is always false. */
    public boolean isStopped() {
        return phase == Phase.STOPPED;
    }

    /** Whether the foundation has yet to start. */
    public boolean isNew() {
        return phase == Phase.NEW;
    }

    /* =============================================================
     * Internal phase
     * ========================================================== */

    @Override
    public String toString() {
        return "FoundationLifecycle[" + phase + "]";
    }

    private enum Phase {
        NEW,
        STARTED,
        STOPPED
    }
}
