package com.arryn.frontiermode.bosstell.enchantments;

import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.enchantment.Enchantment;
import org.jetbrains.annotations.NotNull;

/**
 * Resonance, which has one level. Numbers and nothing else: what the compass does with the enchantment is
 * {@code AmethystCompassItem}'s own refresh.
 *
 * <p>The cost is that of vanilla's Mending ({@code level * 25}), the nearest enchantment vanilla has: treasure-only,
 * {@code RARE} and one level.
 */
// see wiki frontiermode/architecture/special-compass § Intuition and Resonance
@PlatformBound(reason = "enchantment")
public class ResonanceEnchantment extends Enchantment {

    public ResonanceEnchantment() {
        super(Rarity.RARE, AmethystCompassCategory.CATEGORY,
                new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND});
    }

    @Override
    public int getMinCost(int level) {
        return level * 25;
    }

    @Override
    public int getMaxCost(int level) {
        return getMinCost(level) + 50;
    }

    /** Never offered at the table. Like Mending, it is found as loot, by fishing or in a trade. */
    @Override
    public boolean isTreasureOnly() {
        return true;
    }

    @Override
    protected boolean checkCompatibility(@NotNull Enchantment other) {
        return !(other instanceof IntuitionEnchantment) && super.checkCompatibility(other);
    }
}
