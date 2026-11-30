package com.arryn.frontiermode.advancements;

import com.arryn.frontiermode.core.FrontierIds;
import net.minecraft.resources.ResourceLocation;

/**
 * The ids of the advancements code grants (advancements.md § The data files), and the name of a one-criterion
 * advancement's criterion. Each advancement is a data file in each line folder. The tab's root is a data file too,
 * and is not here: vanilla grants it by its own trigger, so no code names it.
 */
public final class AdvancementIds {

    /** The player's first hit on a Keeper. */
    public static final ResourceLocation SOMETHING_ISNT_RIGHT = FrontierIds.of("something_isnt_right");

    /** The credited player's first counted defeat. */
    public static final ResourceLocation THE_FRONTIER_GROWS = FrontierIds.of("the_frontier_grows");

    /** The criterion of an advancement that has one (advancements.md § Vanilla advancements, granted by code). */
    public static final String GRANTED = "granted";

    private AdvancementIds() {
    }
}
