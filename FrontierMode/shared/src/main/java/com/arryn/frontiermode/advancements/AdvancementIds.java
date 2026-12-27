package com.arryn.frontiermode.advancements;

import com.arryn.frontiermode.advancements.common.AdvancementLogic;
import com.arryn.frontiermode.core.FrontierIds;
import net.minecraft.resources.ResourceLocation;

/**
 * The ids of the advancements code grants, built from {@link AdvancementLogic}'s paths, and the name of a
 * one-criterion advancement's criterion. Each advancement is a data file in each line folder. The tab's root is a
 * data file too, and is not here: vanilla grants it by its own trigger, so no code names it.
 */
// see wiki frontiermode/architecture/advancements § The data files
public final class AdvancementIds {

    public static final ResourceLocation FINDERS_KEEPERS = FrontierIds.of(AdvancementLogic.FINDERS_KEEPERS);
    public static final ResourceLocation RULE_3 = FrontierIds.of(AdvancementLogic.RULE_3);
    public static final ResourceLocation LEVEL_UP = FrontierIds.of(AdvancementLogic.LEVEL_UP);
    public static final ResourceLocation BIG_FISH_BIGGER_POND = FrontierIds.of(AdvancementLogic.BIG_FISH_BIGGER_POND);
    public static final ResourceLocation PIONEER = FrontierIds.of(AdvancementLogic.PIONEER);
    public static final ResourceLocation BOLDLY_GO = FrontierIds.of(AdvancementLogic.BOLDLY_GO);
    public static final ResourceLocation I_WILL_SURVIVE = FrontierIds.of(AdvancementLogic.I_WILL_SURVIVE);
    public static final ResourceLocation KEEPERS_HUNTED = FrontierIds.of(AdvancementLogic.KEEPERS_HUNTED);
    public static final ResourceLocation NASTY_BIG_POINTY_TEETH =
            FrontierIds.of(AdvancementLogic.NASTY_BIG_POINTY_TEETH);
    public static final ResourceLocation GOOEY_GOODBYE = FrontierIds.of(AdvancementLogic.GOOEY_GOODBYE);

    /** The criterion of an advancement that has one. */
    // see wiki frontiermode/architecture/advancements § Vanilla advancements, granted by code
    public static final String GRANTED = "granted";

    private AdvancementIds() {
    }
}
