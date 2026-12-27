package com.arryn.frontiermode.core;

import com.arryn.satchel.common.ingress.ModuleEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;

/**
 * An entity that a {@link ScaleSource} may scale is about to take a size: the module's event for the loader's
 * entity-size event, on both lines. Its context is the entity. The event fires from the {@code Entity} constructor
 * and from every {@code refreshDimensions()}, so each line's resolver is the cheap filter
 * ({@link EntityScales#canBeScaled}) and an event is built only for an entity a source may scale.
 *
 * <p>The loader has an eye-height event of its own and never fires it, so the eye height rides on this one.
 */
// see wiki frontiermode/architecture/two-lines § Module events
public interface HitboxResize extends ModuleEvent<Entity> {

    /** The entity being sized. */
    default Entity entity() {
        return context();
    }

    /** The size the entity is about to take, before any scale. */
    EntityDimensions newSize();

    /** Replaces the size, and moves the eye height with it. */
    void resize(EntityDimensions size);
}
