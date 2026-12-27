package com.arryn.frontiermode.admin.enchantments;

import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import org.jetbrains.annotations.NotNull;

/**
 * Admin enchantment: a swing with a stick carrying it is stopped before anything of it happens, and the holder is told
 * what the target is. The work is {@code AdminToolHandlers#onInspectSwing}'s.
 *
 * <p>Treasure-only, not discoverable and not tradeable: never offered at the table, found as loot or sold by a
 * villager. The one way onto a stack is {@code /admin inspectstick}. It is incompatible with
 * {@link DeathTouchEnchantment}, which vanilla checks from both sides, so a stick is one tool or the other.
 */
// see wiki frontiermode/architecture/admin-tools
@PlatformBound(reason = "enchantment")
public class InspectEnchantment extends Enchantment {

    public InspectEnchantment() {
        super(Rarity.VERY_RARE, EnchantmentCategory.WEAPON,
                new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND});
    }

    @Override
    public boolean isTreasureOnly() {
        return true;
    }

    @Override
    public boolean isDiscoverable() {
        return false;
    }

    @Override
    public boolean isTradeable() {
        return false;
    }

    @Override
    protected boolean checkCompatibility(@NotNull Enchantment other) {
        return !(other instanceof DeathTouchEnchantment) && super.checkCompatibility(other);
    }
}
