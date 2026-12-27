package com.arryn.frontiermode.bosstell.common;

import com.arryn.frontiermode.bosstell.common.CompassLogic.EnchantCount;
import com.arryn.frontiermode.core.FrontierIds;
import com.arryn.satchel.common.platform.PlatformBound;
import com.arryn.satchel.common.util.StackData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * How many enchants of Intuition a compass has had: one entry on its stack in a namespace of its own, read and written
 * only through Satchel's {@link StackData}. It is no part of the lock, {@link CompassAttunement}, so it outlasts a
 * Keeper and goes only with the enchant.
 */
// see wiki frontiermode/architecture/special-compass § The enchants a compass has had
@PlatformBound(reason = "stack data namespace")
public final class CompassEnchants {

    private static final ResourceLocation NAMESPACE = FrontierIds.of("compass_enchants");
    private static final String KEY_ENCHANTS = "enchants";
    private static final String KEY_LEVEL = "level";

    private CompassEnchants() {
    }

    /** The stack's count, or empty for a compass without Intuition. */
    public static Optional<EnchantCount> countOf(ItemStack stack) {
        CompoundTag root = StackData.read(stack, NAMESPACE);
        return root.contains(KEY_ENCHANTS)
                ? Optional.of(new EnchantCount(root.getInt(KEY_ENCHANTS), root.getInt(KEY_LEVEL)))
                : Optional.empty();
    }

    /**
     * Brings the stack's count up to the enchant it has now, by {@link CompassLogic#counted}. Nothing is written when that
     * leaves the count as it was, so it can be asked every tick.
     */
    public static void count(ItemStack stack, int enchant) {
        Optional<EnchantCount> before = countOf(stack);
        Optional<EnchantCount> now = CompassLogic.counted(before, enchant);
        if (now.equals(before)) {
            return;
        }
        CompoundTag root = new CompoundTag();
        now.ifPresent(count -> {
            root.putInt(KEY_ENCHANTS, count.enchants());
            root.putInt(KEY_LEVEL, count.level());
        });
        StackData.write(stack, NAMESPACE, root);
    }
}
