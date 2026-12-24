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
 * <p><b>Visual: 32 edited texture frames, no runtime tint.</b> The needle is recolored
 * directly, per-frame, in the actual texture files
 * ({@code textures/item/amethyst_compass_00.png}..{@code _31.png}, the needle's red half
 * repainted purple, casing and the needle's white half left untouched). Color is baked into the
 * pixels, so {@code models/item/amethyst_compass_XX.json} is a single
 * {@code layer0} pointing at those files directly, and no {@code RegisterColorHandlersEvent}
 * registration is needed at all -- only the "angle" property below applies.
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
     * Not wired anywhere else -- registering an {@code Item} does not, by itself, put it in any
     * creative-inventory tab. Never craftable (no recipe exists at all), but creative-menu
     * pickup is a separate, legitimate acquisition path for an admin/debug tool -- same
     * category as vanilla's own command-block or spawn-egg items, which have no recipe either
     * but are still grabbable from creative. Placed in Tools and Utilities, matching where
     * vanilla's own {@code Compass} lives. The Amethyst Eye sits beside it.
     */
    @SubscribeEvent
    public static void onBuildCreativeModeTabContents(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(BossTellRegisters.AMETHYST_COMPASS);
            event.accept(BossTellRegisters.AMETHYST_EYE);
        }
    }
}
