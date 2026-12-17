package test.arryn.frontiermode.keeper.common;

import com.arryn.frontiermode.keeper.common.PlacementSearch;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Keeper § Placement: twenty candidates offered one at a time give the winner the old single loop gave.
 */
class PlacementSearchTest {

    private record Candidate(int id, double score, boolean safe) {
    }

    /** The loop {@code choosePosition} was, with its bookkeeping inline: what the search must keep answering. */
    private static int[] singleLoop(Candidate[] candidates) {
        int bestSafe = -1;
        double bestSafeScore = Double.NEGATIVE_INFINITY;
        int bestAny = -1;
        double bestAnyScore = Double.NEGATIVE_INFINITY;
        for (Candidate c : candidates) {
            if (c.score() > bestAnyScore) {
                bestAnyScore = c.score();
                bestAny = c.id();
            }
            if (c.safe() && c.score() > bestSafeScore) {
                bestSafeScore = c.score();
                bestSafe = c.id();
            }
        }
        return new int[] {bestSafe, bestAny};
    }

    @Test
    void twenty_steps_give_the_winner_the_single_loop_would_have() {
        Random random = new Random(7);
        for (int round = 0; round < 500; round++) {
            Candidate[] candidates = new Candidate[20];
            for (int i = 0; i < 20; i++) {
                // Scores repeat now and then, so the first of equal scores has to win as it did.
                candidates[i] = new Candidate(i, random.nextInt(8) - 3 + (random.nextBoolean() ? 0.5 : 0.0),
                        random.nextInt(4) != 0);
            }

            PlacementSearch<Integer> search = new PlacementSearch<>();
            for (Candidate c : candidates) {
                search.offer(c.id(), c.score(), c.safe());
            }

            int[] expected = singleLoop(candidates);
            assertEquals(20, search.read());
            assertEquals(expected[0] < 0 ? Optional.empty() : Optional.of(expected[0]), search.bestSafe(), "round " + round);
            assertEquals(expected[1], search.bestAny(), "round " + round);
        }
    }

    @Test
    void a_disqualified_candidate_never_wins_the_safe_place_however_it_scores() {
        PlacementSearch<String> search = new PlacementSearch<>();
        search.offer("void", 5.0, false);
        search.offer("grass", 0.25, true);

        assertEquals(Optional.of("grass"), search.bestSafe());
        assertEquals("void", search.bestAny());
    }

    @Test
    void with_every_candidate_disqualified_there_is_no_safe_place_and_the_best_of_any_kind_is_still_known() {
        PlacementSearch<String> search = new PlacementSearch<>();
        search.offer("a", -1.0, false);
        search.offer("b", 2.0, false);
        search.offer("c", 1.0, false);

        assertTrue(search.bestSafe().isEmpty());
        assertEquals("b", search.bestAny());
    }

    @Test
    void the_first_of_two_equal_scores_wins() {
        PlacementSearch<String> search = new PlacementSearch<>();
        search.offer("first", 1.0, true);
        search.offer("second", 1.0, true);

        assertEquals(Optional.of("first"), search.bestSafe());
        assertEquals("first", search.bestAny());
    }

    @Test
    void a_new_search_has_read_nothing_and_has_no_best_of_any_kind() {
        PlacementSearch<String> search = new PlacementSearch<>();

        assertEquals(0, search.read());
        assertTrue(search.bestSafe().isEmpty());
        assertThrows(IllegalStateException.class, search::bestAny);
    }

    @Test
    void a_key_is_new_only_the_first_time() {
        PlacementSearch<String> search = new PlacementSearch<>();

        assertTrue(search.isNew(7L));
        assertFalse(search.isNew(7L));
        assertTrue(search.isNew(8L));
    }
}
