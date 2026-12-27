package com.arryn.frontiermode.core;

import com.arryn.satchel.common.ingress.ModuleEvent;
import net.minecraft.world.entity.projectile.Arrow;

/**
 * A scaled arrow has just been shot: the module's event for the loader's entity-join event, on both lines. Its context
 * is the arrow. An arrow reads its size in its constructor and {@code AbstractArrow}'s constructor sets the owner after
 * that, so on the server it needs one refresh once it is in the level. Each line's resolver passes only a fresh join
 * ({@link #passes}) of an {@link Arrow} whose {@link EntityScales#scaleOf} is not 1.0, so every other join is dropped
 * before an event is built. The client's twin is {@code ScaleRefresh}. {@code CoreConsumers} holds its one consumer.
 *
 * <p>It offers no veto. Valid only during dispatch.
 */
// see wiki frontiermode/architecture/core § Arrow scale
public interface ProjectileJoining extends ModuleEvent<Arrow> {

    /**
     * The resolver's test, the cheap filter for a join, which fires for every entity: a join on a server level that is
     * not a reload with its chunk. The core ingress is on both sides, so the side is tested here.
     */
    static boolean passes(boolean loadedFromDisk, boolean clientSide) {
        return !loadedFromDisk && !clientSide;
    }

    /** The arrow that is joining the level. */
    default Arrow arrow() {
        return context();
    }
}
