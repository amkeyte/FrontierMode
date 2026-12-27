package com.arryn.frontiermode.keeper;

import com.arryn.frontiermode.core.FrontierIds;
import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** The pad's Galena blocks go under Building Blocks. */
// see wiki frontiermode/architecture/keeper/pad § Kits, banks and tiers
@PlatformBound(reason = "registration")
@EventBusSubscriber(modid = FrontierIds.MOD_ID)
public final class KeeperCreativeTabs {

    private KeeperCreativeTabs() {
    }

    @SubscribeEvent
    public static void onBuildCreativeModeTabContents(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) {
            event.accept(KeeperRegisters.PAD_FLOOR_ITEM.get());
            event.accept(KeeperRegisters.GALENA_ITEM.get());
            event.accept(KeeperRegisters.GALENA_POST_ITEM.get());
            event.accept(KeeperRegisters.GALENA_STAIRS_ITEM.get());
        }
    }
}
