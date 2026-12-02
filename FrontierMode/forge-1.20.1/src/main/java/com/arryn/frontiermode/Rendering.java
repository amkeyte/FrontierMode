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
 * Client-side rendering and visual tick hooks.
 * <p>
 * This class is responsible only for visual affordances:
 *  - the debug view's border rings and markers
 *  - particle effects
 * <p>
 * No authority, no level mutation.
 */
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
        // No side check: this method is reached only through Forge's Dist-gated @SubscribeEvent dispatch, and
        // RenderLevelStageEvent never fires on a dedicated server.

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
