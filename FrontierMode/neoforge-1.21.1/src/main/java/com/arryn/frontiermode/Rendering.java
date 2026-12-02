package com.arryn.frontiermode;

import com.arryn.frontiermode.admin.client.AdminViewHits;
import com.arryn.frontiermode.admin.client.AdminViewMarkers;
import com.arryn.frontiermode.admin.client.AdminViewRings;
import com.arryn.frontiermode.core.FrontierIds;
import com.arryn.satchel.common.platform.PlatformBound;
import com.mojang.blaze3d.vertex.PoseStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * Client-side rendering and visual tick hooks.
 * <p>
 * This class is responsible only for visual affordances:
 *  - the debug view's border rings and markers
 *  - particle effects
 * <p>
 * No authority, no level mutation.
 */
@PlatformBound(reason = "render")
@EventBusSubscriber(modid = FrontierIds.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class Rendering {

    private Rendering() {
    }

    /* --------------------------------------------------------------------- */
    /* Render pass                                                            */
    /* --------------------------------------------------------------------- */

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        // No side check: this method is reached only through Forge's Dist-gated @SubscribeEvent dispatch, and
        // RenderLevelStageEvent never fires on a dedicated server.

        // The debug view's border rings; nothing while the view is off.
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            // The chunk-layer stages carry no pose stack on 1.21.1 (the camera is in the model-view matrix
            // already), so a fresh one stands in.
            PoseStack pose = event.getPoseStack() != null ? event.getPoseStack() : new PoseStack();
            AdminViewRings.render(pose);
        }
        // The debug view's markers, drawn where vanilla draws entity text (name tags); nothing while the view is off.
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            PoseStack pose = event.getPoseStack() != null ? event.getPoseStack() : new PoseStack();
            float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);
            AdminViewMarkers.render(pose, event.getCamera(), partialTick);
            // The debug view's hit numbers; nothing while the view is off.
            AdminViewHits.render(pose, event.getCamera(), partialTick);
        }
    }
}
