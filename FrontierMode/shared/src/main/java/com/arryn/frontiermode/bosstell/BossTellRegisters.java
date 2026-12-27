package com.arryn.frontiermode.bosstell;

import com.arryn.frontiermode.bosstell.entities.AmethystEye;
import com.arryn.frontiermode.bosstell.items.AmethystCompassItem;
import com.arryn.frontiermode.bosstell.items.AmethystEyeItem;
import com.arryn.frontiermode.core.FrontierIds;
import com.arryn.frontiermode.core.FrontierRegistrar;
import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;

import java.util.function.Supplier;

/**
 * What the Tell module registers: the compass, the Amethyst Eye and its thrown entity, each through
 * {@link FrontierRegistrar}, and the ids of the compass's two enchantments, which each line registers in its own form.
 */
// see wiki frontiermode/architecture/special-compass § Registration: item, enchantments, and the crafting recipe
@PlatformBound(reason = "registration")
public final class BossTellRegisters {

    private BossTellRegisters() {
    }

    /** Loads this class, which registers on load. {@code FrontierBoot} calls it once the registrar is installed. */
    public static void load() {
    }

    /** Intuition, I to V. */
    public static final ResourceLocation INTUITION = FrontierIds.of("intuition");

    /** Resonance, a flat single level. */
    public static final ResourceLocation RESONANCE = FrontierIds.of("resonance");

    /** The compass: one item for the Amethyst Compass and the Admin Compass, told apart by what the stack holds. */
    public static final Supplier<Item> AMETHYST_COMPASS =
            FrontierRegistrar.item("amethyst_compass", () -> new AmethystCompassItem(new Item.Properties()));

    /** The Amethyst Eye: a thrown, used-up Keeper finder, a stack of 64. */
    // see wiki frontiermode/architecture/amethyst-eye
    public static final Supplier<Item> AMETHYST_EYE =
            FrontierRegistrar.item("amethyst_eye", () -> new AmethystEyeItem(new Item.Properties()));

    /** The thrown Amethyst Eye, sized and tracked as vanilla's own Eye of Ender is. */
    public static final Supplier<EntityType<AmethystEye>> AMETHYST_EYE_ENTITY =
            FrontierRegistrar.entityType("amethyst_eye",
                    () -> EntityType.Builder.<AmethystEye>of(AmethystEye::new, MobCategory.MISC)
                            .sized(0.25F, 0.25F)
                            .clientTrackingRange(4)
                            .updateInterval(4)
                            .build("amethyst_eye"));
}
