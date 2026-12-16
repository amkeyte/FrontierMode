package test.arryn.satchel.land;

import com.arryn.satchel.common.land.LandTurns;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class LandTurnsTest {

    private record Land(String name, int left, boolean waiting) {}

    private static final Land OLD_AND_BIG = new Land("old and big", 900, true);
    private static final Land MIDDLE = new Land("middle", 50, true);
    private static final Land SMALL = new Land("small", 5, true);

    private final LandTurns turns = new LandTurns();

    private Land take(Land... oldestFirst) {
        Optional<Land> next = turns.next(List.of(oldestFirst), Land::left, Land::waiting);
        if (next.isPresent()) turns.taken();
        return next.orElse(null);
    }

    @Test
    void the_smallest_and_the_oldest_take_turns() {
        assertEquals(SMALL, take(OLD_AND_BIG, MIDDLE, SMALL));
        assertEquals(OLD_AND_BIG, take(OLD_AND_BIG, MIDDLE, SMALL));
        assertEquals(SMALL, take(OLD_AND_BIG, MIDDLE, SMALL));
        assertEquals(OLD_AND_BIG, take(OLD_AND_BIG, MIDDLE, SMALL));
    }

    @Test
    void a_tie_goes_to_the_older() {
        Land twin = new Land("twin", 5, true);
        assertEquals(SMALL, take(SMALL, twin));
    }

    @Test
    void one_that_is_not_waiting_is_passed_over_for_both_kinds_of_turn() {
        Land smallNotWaiting = new Land("small", 5, false);
        Land oldNotWaiting = new Land("old", 900, false);
        assertEquals(MIDDLE, take(oldNotWaiting, MIDDLE, smallNotWaiting));
        assertEquals(MIDDLE, take(oldNotWaiting, MIDDLE, smallNotWaiting));
    }

    @Test
    void asking_does_not_use_up_the_turn() {
        List<Land> all = List.of(OLD_AND_BIG, SMALL);
        assertEquals(Optional.of(SMALL), turns.next(all, Land::left, Land::waiting));
        assertEquals(Optional.of(SMALL), turns.next(all, Land::left, Land::waiting));
    }

    @Test
    void nobody_waiting_is_nobody() {
        assertNull(take());
        assertNull(take(new Land("small", 5, false)));
    }
}
