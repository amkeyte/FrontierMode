package test.arryn.satchel.land;

import com.arryn.satchel.common.land.LandClutch;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LandClutchTest {

    private static final int MAX = 8;

    private final LandClutch clutch = new LandClutch();

    /** Runs {@code ticks} ticks with every order in use, and returns the last answer. */
    private int run(int ticks, long headroom, int maximum) {
        int allowed = 0;
        for (int i = 0; i < ticks; i++) allowed = clutch.allow(headroom, maximum, clutch.limit());
        return allowed;
    }

    @Test
    void starts_at_one() {
        assertEquals(1, clutch.allow(40, MAX, 0));
    }

    @Test
    void one_more_after_twenty_spare_ticks_in_a_row() {
        assertEquals(1, run(19, 10, MAX));
        assertEquals(2, run(1, 10, MAX));
        assertEquals(3, run(20, 10, MAX));
    }

    @Test
    void a_tick_with_too_little_to_spare_starts_the_count_again() {
        run(19, 10, MAX);
        run(1, 9, MAX);
        assertEquals(1, run(19, 10, MAX));
        assertEquals(2, run(1, 10, MAX));
    }

    @Test
    void does_not_rise_while_orders_are_left_unused() {
        run(20, 40, MAX);
        for (int i = 0; i < 100; i++) assertEquals(2, clutch.allow(40, MAX, 1));
    }

    @Test
    void stops_at_the_maximum() {
        assertEquals(MAX, run(1000, 40, MAX));
        assertEquals(MAX, clutch.limit());
    }

    @Test
    void halves_at_once_and_again_every_ten_ticks_it_stays_late() {
        run(1000, 40, MAX);
        assertEquals(4, run(1, 0, MAX));
        assertEquals(4, run(9, -5, MAX));
        assertEquals(2, run(1, -5, MAX));
        assertEquals(1, run(10, -5, MAX));
        assertEquals(1, run(100, -5, MAX));
    }

    @Test
    void halves_at_once_each_time_it_turns_late() {
        run(1000, 40, MAX);
        assertEquals(4, run(1, -1, MAX));
        assertEquals(4, run(1, 5, MAX));
        assertEquals(2, run(1, -1, MAX));
    }

    @Test
    void holds_new_orders_more_than_a_second_behind() {
        run(1000, 40, MAX);
        assertEquals(4, run(1, -1000, MAX));
        assertEquals(0, run(1, -1001, MAX));
        assertEquals(4, run(1, -1000, MAX));
    }

    @Test
    void zero_holds_every_new_order_and_keeps_the_limit() {
        run(40, 40, MAX);
        assertEquals(0, run(50, 40, 0));
        assertEquals(3, run(1, 5, MAX));
    }

    @Test
    void a_lower_maximum_counts_at_once() {
        run(1000, 40, MAX);
        assertEquals(2, run(1, 40, 2));
        assertEquals(2, run(100, 40, 2));
    }

    @Test
    void reset_goes_back_to_one() {
        run(1000, 40, MAX);
        clutch.reset();
        assertEquals(1, clutch.allow(40, MAX, 0));
    }
}
