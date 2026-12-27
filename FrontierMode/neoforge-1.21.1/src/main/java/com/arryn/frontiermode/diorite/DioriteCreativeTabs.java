package com.arryn.frontiermode.diorite;

import com.arryn.frontiermode.core.FrontierIds;
import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * Registering an item does not put it in any creative tab. Dust, shard, tree sap and the Wick go under
 * Ingredients, the Striker and the Edge Stone under Tools and Utilities, and the Frontier lantern under
 * Functional Blocks.
 */
// see wiki frontiermode/architecture/diorite-tools § Module shape
@PlatformBound(reason = "registration")
@EventBusSubscriber(modid = FrontierIds.MOD_ID)
public final class DioriteCreativeTabs {

    private DioriteCreativeTabs() {
    }

    @SubscribeEvent
    public static void onBuildCreativeModeTabContents(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            event.accept(DioriteRegisters.DIORITE_DUST.get());
            event.accept(DioriteRegisters.DIORITE_SHARD.get());
            event.accept(DioriteRegisters.TREE_SAP.get());
            event.accept(DioriteRegisters.DIORITE_WICK.get());
        } else if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(DioriteRegisters.DIORITE_STRIKER.get());
            event.accept(DioriteRegisters.EDGE_STONE.get());
        } else if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(DioriteRegisters.FRONTIER_LANTERN_ITEM.get());
        }
    }
}
