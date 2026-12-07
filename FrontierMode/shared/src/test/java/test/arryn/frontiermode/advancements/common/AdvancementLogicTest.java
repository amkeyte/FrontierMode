package test.arryn.frontiermode.advancements.common;

import com.arryn.frontiermode.advancements.common.AdvancementLogic;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a counted defeat grants and when a hit can earn I Will Survive! (advancements.md § The set). */
class AdvancementLogicTest {

    private static final List<String> ALWAYS = List.of("something_isnt_right", "the_frontier_grows");

    private static List<String> atLevel(int level) {
        return AdvancementLogic.forDefeat(level, false, "zombie", false, false);
    }

    private static List<String> plus(String... more) {
        List<String> all = new ArrayList<>(ALWAYS);
        all.addAll(List.of(more));
        return all;
    }

    @Test
    void an_ordinary_first_keeper_grants_the_two_it_always_does() {
        assertEquals(ALWAYS, AdvancementLogic.forDefeat(1, false, "rabbit", false, false));
    }

    @Test
    void each_rung_starts_one_level_past_its_round_number() {
        assertEquals(ALWAYS, atLevel(10));
        assertEquals(plus("big_fish_bigger_pond"), atLevel(11));
        assertEquals(plus("big_fish_bigger_pond"), atLevel(20));
        assertEquals(plus("big_fish_bigger_pond", "pioneer"), atLevel(21));
        assertEquals(plus("big_fish_bigger_pond", "pioneer"), atLevel(30));
        assertEquals(plus("big_fish_bigger_pond", "pioneer", "boldly_go"), atLevel(31));
        assertEquals(plus("big_fish_bigger_pond", "pioneer", "boldly_go"), atLevel(51));
    }

    @Test
    void a_milestone_comes_before_the_rungs_it_is_granted_with() {
        assertEquals(plus("worth_the_fight", "big_fish_bigger_pond", "pioneer", "boldly_go"),
                AdvancementLogic.forDefeat(31, true, "evoker", false, false));
    }

    @Test
    void the_killer_bunny_grants_its_hidden_one() {
        assertEquals(plus("big_fish_bigger_pond", "pioneer", "nasty_big_pointy_teeth"),
                AdvancementLogic.forDefeat(22, false, "killer_bunny", false, false));
    }

    @Test
    void oozing_grants_only_off_peaceful() {
        assertEquals(plus("gooey_goodbye"), AdvancementLogic.forDefeat(2, false, "spider", true, false));
        assertEquals(ALWAYS, AdvancementLogic.forDefeat(2, false, "spider", true, true));
    }

    @Test
    void a_hit_counts_from_level_51_and_not_on_peaceful() {
        assertFalse(AdvancementLogic.deepHit(50, false));
        assertTrue(AdvancementLogic.deepHit(51, false));
        assertFalse(AdvancementLogic.deepHit(51, true));
    }
}
