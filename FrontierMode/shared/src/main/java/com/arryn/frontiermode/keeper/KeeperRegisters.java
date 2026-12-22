package com.arryn.frontiermode.keeper;

import com.arryn.frontiermode.core.FrontierRegistrar;
import com.arryn.frontiermode.keeper.blocks.GalenaBlock;
import com.arryn.frontiermode.keeper.blocks.GalenaPostBlock;
import com.arryn.frontiermode.keeper.blocks.GalenaStairsBlock;
import com.arryn.frontiermode.keeper.items.SunWardItem;
import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

import java.util.function.Supplier;

/**
 * What the Keeper module registers: the Sun Ward (keeper.md § Fire and sun), the pad's Galena blocks and their items
 * (keeper/pad.md § The pad's blocks) and the pad heart's block, through {@link FrontierRegistrar}. The equip call that uses the Sun Ward is {@link KeeperItems}.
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
     * pad around it, with no item and no drop.
     */
    public static final Supplier<Block> PAD_HEART = FrontierRegistrar.block("pad_heart",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE)
                    .sound(SoundType.AMETHYST)
                    .strength(-1.0F, 3600000.0F)
                    .pushReaction(PushReaction.BLOCK)
                    .noLootTable()));

    public static final Supplier<GalenaBlock> PAD_FLOOR =
            FrontierRegistrar.block("pad_floor", () -> new GalenaBlock(galenaProperties(), false));

    public static final Supplier<GalenaBlock> GALENA = FrontierRegistrar.block("galena", () -> new GalenaBlock(
            galenaProperties()
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false),
            true));

    public static final Supplier<GalenaPostBlock> GALENA_POST =
            FrontierRegistrar.block("galena_post", () -> new GalenaPostBlock(galenaProperties()));

    public static final Supplier<GalenaStairsBlock> GALENA_STAIRS = FrontierRegistrar.block("galena_stairs",
            () -> new GalenaStairsBlock(GALENA.get().defaultBlockState(), galenaProperties()));

    public static final Supplier<Item> PAD_FLOOR_ITEM = blockItem("pad_floor", PAD_FLOOR);
    public static final Supplier<Item> GALENA_ITEM = blockItem("galena", GALENA);
    public static final Supplier<Item> GALENA_POST_ITEM = blockItem("galena_post", GALENA_POST);
    public static final Supplier<Item> GALENA_STAIRS_ITEM = blockItem("galena_stairs", GALENA_STAIRS);

    /** Whether {@code state} is one of the blocks with veins to light. */
    public static boolean isVeined(BlockState state) {
        return state.is(PAD_FLOOR.get()) || state.is(GALENA.get()) || state.is(GALENA_POST.get())
                || state.is(GALENA_STAIRS.get());
    }

    // Bedrock's hardness: nothing breaks or moves a pad in survival.
    private static BlockBehaviour.Properties galenaProperties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_GRAY)
                .sound(SoundType.STONE)
                .strength(-1.0F, 3600000.0F)
                .pushReaction(PushReaction.BLOCK)
                .noLootTable();
    }

    private static Supplier<Item> blockItem(String name, Supplier<? extends Block> block) {
        return FrontierRegistrar.item(name, () -> new BlockItem(block.get(), new Item.Properties()));
    }
}
