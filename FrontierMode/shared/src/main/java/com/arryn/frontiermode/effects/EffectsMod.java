package com.arryn.frontiermode.effects;

import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.core.particles.DustParticleOptions;
import org.joml.Vector3f;

/**
 * Entry point for the Effects module, which plays particles, sounds and boss bars for the other modules, through
 * {@link com.arryn.frontiermode.effects.server.EffectsAPI} and
 * {@link com.arryn.frontiermode.effects.client.ClientEffectsAPI}, so that none of them does its own.
 *
 * <p>It has no fixture, bundle or jig: playing an effect leaves nothing to keep.
 */
// see wiki frontiermode/architecture/effects § Module shape
public final class EffectsMod {

    private EffectsMod() {
    }

    /**
     * The Wilds' color: vanilla dust in the color of the poison effect. Purple is the Keeper's, on the shared
     * amethyst particle.
     */
    public static final DustParticleOptions POISON_DUST =
            new DustParticleOptions(new Vector3f(0.31F, 0.58F, 0.19F), 1.0F);

    public static void init() {
        OUT.info("[Effects] init(): Module initiating.");
    }
}
