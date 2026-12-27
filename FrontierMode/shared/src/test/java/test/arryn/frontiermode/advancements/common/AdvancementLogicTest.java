package test.arryn.frontiermode.advancements.common;

import com.arryn.frontiermode.advancements.common.AdvancementLogic;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a counted defeat grants and when a hit can earn I Will Survive!. */
// see wiki frontiermode/architecture/advancements § The set
class AdvancementLogicTest {

    private static final List<String> ALWAYS = List.of("finders_keepers", "level_up");

    private static List<String> atLevel(int level) {
        return AdvancementLogic.forDefeat(level, "zombie", false, false);
    }

    private static List<String> plus(String... more) {
        List<String> all = new ArrayList<>(ALWAYS);
        all.addAll(List.of(more));
        return all;
    }

    @Test
    void an_ordinary_first_keeper_grants_the_two_it_always_does() {
        assertEquals(ALWAYS, AdvancementLogic.forDefeat(1, "rabbit", false, false));
    }

    @Test
    void each_rung_starts_at_its_round_number() {
        assertEquals(ALWAYS, atLevel(9));
        assertEquals(plus("big_fish_bigger_pond"), atLevel(10));
        assertEquals(plus("big_fish_bigger_pond"), atLevel(19));
        assertEquals(plus("big_fish_bigger_pond", "pioneer"), atLevel(20));
        assertEquals(plus("big_fish_bigger_pond", "pioneer"), atLevel(29));
        assertEquals(plus("big_fish_bigger_pond", "pioneer", "boldly_go"), atLevel(30));
        assertEquals(plus("big_fish_bigger_pond", "pioneer", "boldly_go"), atLevel(50));
    }

    @Test
    void the_killer_bunny_grants_its_hidden_one() {
        assertEquals(plus("big_fish_bigger_pond", "pioneer", "nasty_big_pointy_teeth"),
                AdvancementLogic.forDefeat(22, "killer_bunny", false, false));
    }

    @Test
    void oozing_grants_only_off_peaceful() {
        assertEquals(plus("gooey_goodbye"), AdvancementLogic.forDefeat(2, "spider", true, false));
        assertEquals(ALWAYS, AdvancementLogic.forDefeat(2, "spider", true, true));
    }

    @Test
    void a_hit_counts_from_level_50_and_not_on_peaceful() {
        assertFalse(AdvancementLogic.deepHit(49, false));
        assertTrue(AdvancementLogic.deepHit(50, false));
        assertFalse(AdvancementLogic.deepHit(50, true));
    }
}
