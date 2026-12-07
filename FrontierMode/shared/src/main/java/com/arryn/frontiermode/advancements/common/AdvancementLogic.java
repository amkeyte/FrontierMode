package com.arryn.frontiermode.advancements.common;

import java.util.ArrayList;
import java.util.List;

/**
 * The advancements' rules (advancements.md § The set), pure and with no Minecraft types, so the deep rungs are tested
 * without a run that reaches them: each advancement's id path, what a counted defeat grants, and whether a Keeper's
 * hit can earn I Will Survive!. A level is the number players are told, a Keeper's path position.
 */
public final class AdvancementLogic {

    public static final String SOMETHING_ISNT_RIGHT = "something_isnt_right";
    public static final String RULE_3 = "rule_3";
    public static final String THE_FRONTIER_GROWS = "the_frontier_grows";
    public static final String WORTH_THE_FIGHT = "worth_the_fight";
    public static final String BIG_FISH_BIGGER_POND = "big_fish_bigger_pond";
    public static final String PIONEER = "pioneer";
    public static final String BOLDLY_GO = "boldly_go";
    public static final String I_WILL_SURVIVE = "i_will_survive";
    public static final String KEEPERS_HUNTED = "keepers_hunted";
    public static final String NASTY_BIG_POINTY_TEETH = "nasty_big_pointy_teeth";
    public static final String GOOEY_GOODBYE = "gooey_goodbye";

    private static final int BIG_FISH_LEVEL = 11;
    private static final int PIONEER_LEVEL = 21;
    private static final int BOLDLY_GO_LEVEL = 31;
    private static final int I_WILL_SURVIVE_LEVEL = 51;

    private static final String KILLER_BUNNY = "killer_bunny";

    private AdvancementLogic() {
    }

    /**
     * The paths of the one-criterion advancements a counted defeat grants, in the page's order. Keepers Hunted is not
     * among them: it takes the body's name as its criterion.
     */
    public static List<String> forDefeat(int level, boolean milestone, String body, boolean oozing, boolean peaceful) {
        List<String> earned = new ArrayList<>();
        earned.add(SOMETHING_ISNT_RIGHT);
        earned.add(THE_FRONTIER_GROWS);
        if (milestone) {
            earned.add(WORTH_THE_FIGHT);
        }
        if (level >= BIG_FISH_LEVEL) {
            earned.add(BIG_FISH_BIGGER_POND);
        }
        if (level >= PIONEER_LEVEL) {
            earned.add(PIONEER);
        }
        if (level >= BOLDLY_GO_LEVEL) {
            earned.add(BOLDLY_GO);
        }
        if (KILLER_BUNNY.equals(body)) {
            earned.add(NASTY_BIG_POINTY_TEETH);
        }
        if (oozing && !peaceful) {
            earned.add(GOOEY_GOODBYE);
        }
        return List.copyOf(earned);
    }

    /** Whether a hit from a Keeper at {@code level} can earn I Will Survive!. */
    public static boolean deepHit(int level, boolean peaceful) {
        return level >= I_WILL_SURVIVE_LEVEL && !peaceful;
    }
}
