package com.arryn.frontiermode.effects.client;

import com.arryn.frontiermode.FrontierRegisters;
import com.arryn.frontiermode.core.FrontierIds;
import com.arryn.satchel.common.platform.PlatformBound;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

/**
 * {@code neoforge-1.21.1}'s client wiring for the shared amethyst particle: its provider, over the frames its particle file
 * lists. MOD-bus, {@code Dist.CLIENT}-only, so no client class loads on a dedicated server.
 */
@PlatformBound(reason = "registration")
@EventBusSubscriber(modid = FrontierIds.MOD_ID, value = Dist.CLIENT)
public final class EffectsClientEvents {

    private EffectsClientEvents() {
    }

    @SubscribeEvent
    public static void onRegisterParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(FrontierRegisters.AMETHYST_PARTICLE.get(), AmethystParticle.Provider::new);
    }
}
