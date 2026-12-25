package com.arryn.frontiermode.bosstell.enchantments;

import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.enchantment.Enchantment;
import org.jetbrains.annotations.NotNull;

/**
 * Intuition I to V, per
 * wiki/frontiermode/architecture/special-compass.md#intuition-and-resonance-what-the-enchant-classes-need-to-do-and-dont.
 * Numbers and nothing else: what the compass does with the enchantment is {@code AmethystCompassItem}'s own refresh, which
 * reads the level off the stack.
 *
 * <p>The cost starts low, so I is in reach of a table with no bookshelves. The most a table reaches for a compass is 40,
 * and V starts at 41, so the table gives up to IV.
 */
@PlatformBound(reason = "enchantment")
public class IntuitionEnchantment extends Enchantment {

    public IntuitionEnchantment() {
        super(Rarity.RARE, AmethystCompassCategory.CATEGORY,
                new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND});
    }

    @Override
    public int getMaxLevel() {
        return 5;
    }

    @Override
    public int getMinCost(int level) {
        return 1 + (level - 1) * 10;
    }

    @Override
    public int getMaxCost(int level) {
        return getMinCost(level) + 50;
    }

    /** Ordinary enchant-table/anvil availability -- not treasure-only (base default already
     * returns {@code false}; stated explicitly since Resonance, its counterpart, is the
     * opposite). */
    @Override
    public boolean isTreasureOnly() {
        return false;
    }

    @Override
    protected boolean checkCompatibility(@NotNull Enchantment other) {
        return !(other instanceof ResonanceEnchantment) && super.checkCompatibility(other);
    }
}
