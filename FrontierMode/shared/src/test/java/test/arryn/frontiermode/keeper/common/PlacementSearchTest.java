package test.arryn.frontiermode.keeper.common;

import com.arryn.frontiermode.keeper.common.PlacementSearch;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which spot wins a round, when the search takes another round, and what is left when no round finds a safe spot. */
// see wiki frontiermode/architecture/keeper/creation § Placement
class PlacementSearchTest {

    private static final int SPOTS = 20;
    private static final int ROUNDS = 5;

    private record Candidate(int id, double score, boolean safe) {
    }

    /** A search under way, each spot offered in a chunk of its own. */
    private static <T> PlacementSearch<T> search(int rounds) {
        return new PlacementSearch<>(SPOTS, rounds);
    }

    private static <T> void offer(PlacementSearch<T> search, T ground, double score, boolean safe) {
        search.offer(search.read(), ground, score, safe);
    }

    /** One pass over all the candidates with its bookkeeping inline: what the search must keep answering. */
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
                // Scores repeat now and then, so this also tests that the first of equal scores wins.
                candidates[i] = new Candidate(i, random.nextInt(8) - 3 + (random.nextBoolean() ? 0.5 : 0.0),
                        random.nextInt(4) != 0);
            }

            PlacementSearch<Integer> search = search(1);
            for (Candidate c : candidates) {
                assertFalse(search.isOver());
                offer(search, c.id(), c.score(), c.safe());
            }
            assertTrue(search.isOver());

            int[] expected = singleLoop(candidates);
            assertEquals(20, search.read());
            assertEquals(expected[0] < 0 ? Optional.empty() : Optional.of(expected[0]), search.bestSafe(), "round " + round);
            assertEquals(expected[1], search.bestAny(), "round " + round);
        }
    }

    @Test
    void a_disqualified_candidate_never_wins_the_safe_place_however_it_scores() {
        PlacementSearch<String> search = search(1);
        offer(search, "void", 5.0, false);
        offer(search, "grass", 0.25, true);

        assertEquals(Optional.of("grass"), search.bestSafe());
        assertEquals("void", search.bestAny());
    }

    @Test
    void with_every_candidate_disqualified_there_is_no_safe_place_and_the_best_of_any_kind_is_still_known() {
        PlacementSearch<String> search = search(1);
        offer(search, "a", -1.0, false);
        offer(search, "b", 2.0, false);
        offer(search, "c", 1.0, false);

        assertTrue(search.bestSafe().isEmpty());
        assertEquals("b", search.bestAny());
    }

    @Test
    void the_first_of_two_equal_scores_wins() {
        PlacementSearch<String> search = search(1);
        offer(search, "first", 1.0, true);
        offer(search, "second", 1.0, true);

        assertEquals(Optional.of("first"), search.bestSafe());
        assertEquals("first", search.bestAny());
    }

    @Test
    void a_new_search_has_read_nothing_and_has_no_best_of_any_kind() {
        PlacementSearch<String> search = search(1);

        assertEquals(0, search.read());
        assertEquals(0, search.round());
        assertFalse(search.isOver());
        assertTrue(search.bestSafe().isEmpty());
        assertThrows(IllegalStateException.class, search::bestAny);
    }

    @Test
    void a_chunk_counts_as_scored_once_a_spot_in_it_is_read_and_through_later_rounds() {
        PlacementSearch<String> search = search(ROUNDS);
        assertFalse(search.hasScored(7L));
        assertFalse(search.hasScored(7L)); // asking does not mark it

        search.offer(7L, "water", 0.0, false);
        for (int i = 1; i < 2 * SPOTS; i++) {
            search.offer(100L + i, "water", 0.0, false);
        }
        assertEquals(2, search.round());
        assertTrue(search.hasScored(7L));
        assertFalse(search.hasScored(8L));
    }

    @Test
    void a_round_with_a_safe_spot_is_read_to_its_end_and_is_the_last() {
        PlacementSearch<String> search = search(ROUNDS);
        offer(search, "early", 0.5, true);
        for (int i = 1; i < SPOTS - 1; i++) {
            assertFalse(search.isOver(), "after " + search.read());
            offer(search, "water", 0.9, false);
        }
        assertFalse(search.isOver());
        offer(search, "last", 0.75, true);

        assertTrue(search.isOver());
        assertEquals(1, search.round());
        assertEquals(Optional.of("last"), search.bestSafe());
    }

    @Test
    void a_round_with_no_safe_spot_is_followed_by_another() {
        PlacementSearch<String> search = search(ROUNDS);
        for (int i = 0; i < SPOTS; i++) {
            offer(search, "water", 0.9, false);
        }
        assertFalse(search.isOver());

        offer(search, "grass", 0.25, true);
        assertEquals(2, search.round());
        for (int i = 1; i < SPOTS; i++) {
            assertFalse(search.isOver(), "after " + search.read());
            offer(search, "water", 0.9, false);
        }
        assertTrue(search.isOver());
        assertEquals(2 * SPOTS, search.read());
        assertEquals(Optional.of("grass"), search.bestSafe());
    }

    @Test
    void after_the_last_round_the_best_of_any_kind_is_the_best_of_all_the_rounds() {
        PlacementSearch<Integer> search = search(ROUNDS);
        int best = SPOTS + 3; // in the second round
        for (int i = 0; i < ROUNDS * SPOTS; i++) {
            assertFalse(search.isOver(), "after " + i);
            offer(search, i, i == best ? 0.9 : 0.1, false);
        }

        assertTrue(search.isOver());
        assertEquals(100, search.read());
        assertEquals(5, search.round());
        assertTrue(search.bestSafe().isEmpty());
        assertEquals(best, search.bestAny());
    }

    @Test
    void a_search_of_one_round_ends_with_it_whatever_it_found() {
        PlacementSearch<String> search = search(1);
        for (int i = 0; i < SPOTS; i++) {
            assertFalse(search.isOver());
            offer(search, "water", 0.1, false);
        }
        assertTrue(search.isOver());
        assertEquals(1, search.round());
    }
}
