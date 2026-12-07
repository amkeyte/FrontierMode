package com.arryn.frontiermode.advancements;

import com.arryn.frontiermode.advancements.common.AdvancementLogic;
import com.arryn.frontiermode.core.FrontierIds;
import net.minecraft.resources.ResourceLocation;

/**
 * The ids of the advancements code grants (advancements.md § The data files), built from
 * {@link AdvancementLogic}'s paths, and the name of a one-criterion advancement's criterion. Each advancement is a
 * data file in each line folder. The tab's root is a data file too, and is not here: vanilla grants it by its own
 * trigger, so no code names it.
 */
public final class AdvancementIds {

    public static final ResourceLocation SOMETHING_ISNT_RIGHT = FrontierIds.of(AdvancementLogic.SOMETHING_ISNT_RIGHT);
    public static final ResourceLocation RULE_3 = FrontierIds.of(AdvancementLogic.RULE_3);
    public static final ResourceLocation THE_FRONTIER_GROWS = FrontierIds.of(AdvancementLogic.THE_FRONTIER_GROWS);
    public static final ResourceLocation WORTH_THE_FIGHT = FrontierIds.of(AdvancementLogic.WORTH_THE_FIGHT);
    public static final ResourceLocation BIG_FISH_BIGGER_POND = FrontierIds.of(AdvancementLogic.BIG_FISH_BIGGER_POND);
    public static final ResourceLocation PIONEER = FrontierIds.of(AdvancementLogic.PIONEER);
    public static final ResourceLocation BOLDLY_GO = FrontierIds.of(AdvancementLogic.BOLDLY_GO);
    public static final ResourceLocation I_WILL_SURVIVE = FrontierIds.of(AdvancementLogic.I_WILL_SURVIVE);
    public static final ResourceLocation KEEPERS_HUNTED = FrontierIds.of(AdvancementLogic.KEEPERS_HUNTED);
    public static final ResourceLocation NASTY_BIG_POINTY_TEETH =
            FrontierIds.of(AdvancementLogic.NASTY_BIG_POINTY_TEETH);
    public static final ResourceLocation GOOEY_GOODBYE = FrontierIds.of(AdvancementLogic.GOOEY_GOODBYE);

    /** The criterion of an advancement that has one (advancements.md § Vanilla advancements, granted by code). */
    public static final String GRANTED = "granted";

    private AdvancementIds() {
    }
}
