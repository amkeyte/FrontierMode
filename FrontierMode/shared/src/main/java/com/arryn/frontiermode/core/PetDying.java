package com.arryn.frontiermode.core;

import com.arryn.satchel.common.ingress.ModuleEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.TamableAnimal;

/**
 * A player's pet is taking the hit that kills it, and its death message is not built yet: the module's event for the
 * loader's damage event, on both lines. Not the death event, which comes after {@code TamableAnimal} has built the
 * message. Its context is the pet. Each line's resolver passes only a killing hit on a server player's tame animal, and
 * subscribes at lowest priority.
 */
// see wiki frontiermode/architecture/core § Death lines
public interface PetDying extends ModuleEvent<TamableAnimal> {

    /** The pet that is dying. */
    default TamableAnimal pet() {
        return context();
    }

    /** What dealt the blow. */
    DamageSource source();
}
