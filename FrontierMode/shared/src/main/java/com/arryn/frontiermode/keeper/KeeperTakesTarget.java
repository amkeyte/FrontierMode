package com.arryn.frontiermode.keeper;

import com.arryn.satchel.common.ingress.ModuleEvent;
import com.arryn.satchel.common.jig.guts.ScopeInfo;

/**
 * A boss is about to take an attack target: the module's event for the loader's change-target event, server only, on
 * both lines, and the other direction from {@link KeeperTargetChange}. Its context is the boss's own mob scope. It is
 * built only when the mob changing its target is a boss and the new target is not empty. {@code Harmless} cancels it on
 * Peaceful.
 */
// see wiki frontiermode/architecture/keeper/pad § It harms no one: Harmless
public interface KeeperTakesTarget extends ModuleEvent<ScopeInfo> {

    /** Keeps the boss's current target, so a boss with none gets none. */
    void cancel();
}
