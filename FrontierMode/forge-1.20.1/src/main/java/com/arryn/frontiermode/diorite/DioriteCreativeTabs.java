package com.arryn.frontiermode.diorite;

import com.arryn.frontiermode.core.FrontierIds;
import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Registering an item does not put it in any creative tab. Dust, shard, tree sap and the Wick go under
 * Ingredients, the Striker under Tools and Utilities beside flint and steel (diorite-tools.md § Module shape).
 */
@PlatformBound(reason = "registration")
@Mod.EventBusSubscriber(modid = FrontierIds.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class DioriteCreativeTabs {

    private DioriteCreativeTabs() {
    }

    @SubscribeEvent
    public static void onBuildCreativeModeTabContents(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            event.accept(DioriteRegisters.DIORITE_DUST);
            event.accept(DioriteRegisters.DIORITE_SHARD);
            event.accept(DioriteRegisters.TREE_SAP);
            event.accept(DioriteRegisters.DIORITE_WICK);
        } else if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(DioriteRegisters.DIORITE_STRIKER);
            event.accept(DioriteRegisters.EDGE_STONE);
        }
    }
}
