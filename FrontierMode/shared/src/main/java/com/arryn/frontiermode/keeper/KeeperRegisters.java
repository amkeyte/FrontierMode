package com.arryn.frontiermode.keeper;

import com.arryn.frontiermode.core.FrontierRegistrar;
import com.arryn.frontiermode.keeper.common.items.SunWardItem;
import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

import java.util.function.Supplier;

/**
 * What the Keeper module registers: the Sun Ward (keeper.md § Fire and sun) and the pad heart's block (§ The pad
 * heart), through {@link FrontierRegistrar}. The equip call that uses the Sun Ward is {@link KeeperItems}.
 */
@PlatformBound(reason = "registration")
public final class KeeperRegisters {

    private KeeperRegisters() {
    }

    /** Loads this class, which registers on load. {@code FrontierBoot} calls it once the registrar is installed. */
    public static void load() {
    }

    public static final Supplier<Item> SUN_WARD = FrontierRegistrar.item("sun_ward", SunWardItem::new);

    /**
     * The center of a living Keeper's pad on Peaceful: an amethyst block to look at and to hear, as unbreakable as the
     * bedrock around it, with no item and no drop.
     */
    public static final Supplier<Block> PAD_HEART = FrontierRegistrar.block("pad_heart",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE)
                    .sound(SoundType.AMETHYST)
                    .strength(-1.0F, 3600000.0F)
                    .pushReaction(PushReaction.BLOCK)
                    .noLootTable()));
}
