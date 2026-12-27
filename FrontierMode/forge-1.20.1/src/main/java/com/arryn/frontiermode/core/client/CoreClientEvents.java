package com.arryn.frontiermode.core.client;

import com.arryn.frontiermode.core.FrontierIds;
import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Client wiring for the arrow's look: {@link ScaledArrowRenderer} replaces vanilla's renderer for arrows, so a mod that
 * replaces it too wins or loses by load order. MOD-bus, {@code Dist.CLIENT}-only, so no client class loads on a
 * dedicated server.
 */
// see wiki frontiermode/architecture/core § Arrow scale
@PlatformBound(reason = "render")
@Mod.EventBusSubscriber(modid = FrontierIds.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CoreClientEvents {

    private CoreClientEvents() {
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(EntityType.ARROW, ScaledArrowRenderer::new);
    }
}
