package com.arryn.frontiermode;

import com.arryn.frontiermode.admin.client.AdminViewHits;
import com.arryn.frontiermode.admin.client.AdminViewMarkers;
import com.arryn.frontiermode.admin.client.AdminViewRings;
import com.arryn.frontiermode.core.FrontierIds;
import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Draws the debug view in the level: the border rings, the markers over tracked mobs and the hit numbers. Nothing is
 * drawn while the view is off. Client only: the class is subscribed for {@code Dist.CLIENT} and never loads on a
 * dedicated server.
 */
// see wiki frontiermode/architecture/admin-tools § Debug view
@PlatformBound(reason = "render")
@Mod.EventBusSubscriber(
        modid = FrontierIds.MOD_ID,
        value = Dist.CLIENT
)
public final class Rendering {

    private Rendering() {
    }

    /* --------------------------------------------------------------------- */
    /* Render pass                                                            */
    /* --------------------------------------------------------------------- */

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        // No side check: the class is subscribed on the client only.

        // The debug view's border rings; draws nothing while the view is off.
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            AdminViewRings.render(event.getPoseStack());
            // The debug view's markers; draws nothing while the view is off.
            AdminViewMarkers.render(event.getPoseStack(), event.getCamera(), event.getPartialTick());
            // The debug view's hit numbers; nothing while the view is off.
            AdminViewHits.render(event.getPoseStack(), event.getCamera(), event.getPartialTick());
        }
    }
}
