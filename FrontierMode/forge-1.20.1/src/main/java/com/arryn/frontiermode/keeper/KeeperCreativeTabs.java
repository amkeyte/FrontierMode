package com.arryn.frontiermode.keeper;

import com.arryn.frontiermode.core.FrontierIds;
import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The pad's Galena blocks go under Building Blocks. */
// see wiki frontiermode/architecture/keeper/pad § Kits, banks and tiers
@PlatformBound(reason = "registration")
@Mod.EventBusSubscriber(modid = FrontierIds.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class KeeperCreativeTabs {

    private KeeperCreativeTabs() {
    }

    @SubscribeEvent
    public static void onBuildCreativeModeTabContents(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) {
            event.accept(KeeperRegisters.PAD_FLOOR_ITEM);
            event.accept(KeeperRegisters.GALENA_ITEM);
            event.accept(KeeperRegisters.GALENA_POST_ITEM);
            event.accept(KeeperRegisters.GALENA_STAIRS_ITEM);
        }
    }
}
