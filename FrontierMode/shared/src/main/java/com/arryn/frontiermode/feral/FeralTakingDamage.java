package com.arryn.frontiermode.feral;

import com.arryn.frontiermode.sentinel.SentinelMarkers;
import com.arryn.satchel.common.ingress.ModuleEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;

/**
 * A Feral mob is about to take damage, and the amount can still be changed: the feral module's event for the loader's
 * damage event at the stage after armor and magic reduction, server only. Its context is the mob. The loader's event
 * fires for every entity that takes damage, so each line's resolver asks {@link #passes}. {@code FeralArmor} is its
 * one consumer.
 *
 * <p>{@link #amount()} reads the live event. Valid only during dispatch.
 */
// see wiki frontiermode/architecture/two-lines § Damage stages on each line,
//     wiki frontiermode/architecture/feral/spawning § Feral answer armor
public interface FeralTakingDamage extends ModuleEvent<Mob> {

    /**
     * The resolver's test: a mob that carries the Feral record and is not a Sentinel. A Sentinel that joined in the
     * Wilds carries the record too, and answers as a Sentinel, so no hit is divided twice.
     */
    static boolean passes(Entity entity) {
        return FeralData.has(entity) && !SentinelMarkers.isSentinel(entity);
    }

    /** The Feral mob being hit. */
    default Mob mob() {
        return context();
    }

    /** The level the mob is in. */
    Level level();

    /** What is dealing the damage; its causing entity is who hit. */
    DamageSource source();

    /** The damage about to come off, after armor. Live. */
    float amount();

    void setAmount(float amount);
}
