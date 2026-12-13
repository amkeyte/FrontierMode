package com.arryn.frontiermode.effects.client;

import com.arryn.frontiermode.FrontierRegisters;
import com.arryn.frontiermode.core.FrontierIds;
import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * {@code forge-1.20.1}'s client wiring for the shared amethyst particle: its provider, over the frames its particle file
 * lists. MOD-bus, {@code Dist.CLIENT}-only, so no client class loads on a dedicated server.
 */
@PlatformBound(reason = "registration")
@Mod.EventBusSubscriber(modid = FrontierIds.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class EffectsClientEvents {

    private EffectsClientEvents() {
    }

    @SubscribeEvent
    public static void onRegisterParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(FrontierRegisters.AMETHYST_PARTICLE.get(), AmethystParticle.Provider::new);
    }
}
