package com.arryn.frontiermode.bosstell.client;

import com.arryn.frontiermode.bosstell.BossTellRegisters;
import com.arryn.frontiermode.bosstell.items.AmethystCompassItem;
import com.arryn.frontiermode.core.FrontierIds;
import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.CompassItemPropertyFunction;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Client-only wiring for {@code AmethystCompassItem}'s visual. Vanilla's needle-rotation model system is registered per
 * exact {@code Item} instance ({@code ItemProperties.register(Items.COMPASS, "angle", ...)}, a {@code Map<Item, ...>}
 * keyed by reference), so this item registers its own.
 *
 * <p><b>The needle is vanilla's, and the target is the lock's</b> ({@code AmethystCompassItem.needleTarget}). With no
 * target vanilla's needle spins: for a compass with no lock, and for anyone but the lock's owner. The viewer is this
 * client's own player and not the entity vanilla hands over, which is whatever holds the stack: another player, or an
 * item frame. Vanilla's own compass points at the world's spawn instead, and this one has no such fallback.
 *
 * <p><b>The look is 32 texture frames, with no tint.</b> Each frame ({@code textures/item/amethyst_compass_00.png} to
 * {@code _31.png}) is vanilla's with the red half of the needle painted purple. The color is in the pixels, so each
 * {@code models/item/amethyst_compass_XX.json} is a single {@code layer0} and no item color is registered.
 */
@PlatformBound(reason = "registration")
@Mod.EventBusSubscriber(modid = FrontierIds.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class AmethystCompassClient {

    private AmethystCompassClient() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        ItemProperties.register(
                BossTellRegisters.AMETHYST_COMPASS.get(),
                FrontierIds.of("minecraft", "angle"),
                new CompassItemPropertyFunction((level, stack, entity) -> {
                    Player viewer = Minecraft.getInstance().player;
                    return viewer == null ? null
                            : AmethystCompassItem.needleTarget(stack, viewer.getUUID()).orElse(null);
                })
        );
    }

    /**
     * Registering an item does not put it in any creative tab. The compass and the Amethyst Eye go under Tools and
     * Utilities, where vanilla's own compass is.
     */
    @SubscribeEvent
    public static void onBuildCreativeModeTabContents(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(BossTellRegisters.AMETHYST_COMPASS);
            event.accept(BossTellRegisters.AMETHYST_EYE);
        }
    }
}
