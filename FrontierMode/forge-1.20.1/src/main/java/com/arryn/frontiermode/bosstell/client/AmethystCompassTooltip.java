package com.arryn.frontiermode.bosstell.client;

import com.arryn.frontiermode.bosstell.items.AmethystCompassItem;
import com.arryn.frontiermode.core.FrontierIds;
import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The Amethyst Compass's tooltip line on {@code forge-1.20.1}: the item tooltip event, which both loaders post,
 * adds the line {@link AmethystCompassItem#tooltipLine} gives for the stack and the player looking at it. It is an
 * event and not an override of the item's tooltip method, because that method's form differs by line. Client-only
 * ({@code Dist.CLIENT}).
 */
// see wiki frontiermode/architecture/two-lines § Overrides whose form differs
@PlatformBound(reason = "render")
@Mod.EventBusSubscriber(modid = FrontierIds.MOD_ID, value = Dist.CLIENT)
public final class AmethystCompassTooltip {

    private AmethystCompassTooltip() {
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        // This client's own player, wherever the stack is. There is none while a world loads.
        Player viewer = Minecraft.getInstance().player;
        if (viewer != null && event.getItemStack().getItem() instanceof AmethystCompassItem) {
            AmethystCompassItem.tooltipLine(event.getItemStack(), viewer.getUUID()).ifPresent(event.getToolTip()::add);
        }
    }
}
