package com.arryn.frontiermode.admin.enchantments;

import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import org.jetbrains.annotations.NotNull;

/**
 * Admin enchantment: any hit landed with a weapon carrying it kills the target outright. The kill is
 * {@code AdminToolHandlers#onDeathTouchHit}'s, which raises the damage of the hit. It may go on any weapon
 * ({@code EnchantmentCategory.WEAPON}), since the point is to kill anything with whatever is in hand.
 *
 * <p>Treasure-only, not discoverable, not tradeable and {@code VERY_RARE}: never offered at the table, found as loot or
 * sold by a villager. (Vanilla's librarian offers every enchantment whose {@code isTradeable()} is true, treasure-only
 * ones included.) The one way onto a stack is {@code /admin deathstick}.
 */
// see wiki frontiermode/architecture/admin-tools § The hit events
@PlatformBound(reason = "enchantment")
public class DeathTouchEnchantment extends Enchantment {

    public DeathTouchEnchantment() {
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

    /**
     * A bonus of 1 at any level and against any target, so that the hit always happens. Vanilla's {@code Player#attack}
     * hurts the target only when the attack damage or the enchantment bonus is above 0, and deep in the Wilds the
     * Weakness of Frontier Sickness takes the attack damage to 0. With no bonus the target would not be hurt,
     * {@code LivingHurtEvent} would not fire, and the kill would never run.
     */
    @SuppressWarnings("deprecation")
    @Override
    public float getDamageBonus(int level, @NotNull MobType mobType) {
        return 1.0F;
    }
}
