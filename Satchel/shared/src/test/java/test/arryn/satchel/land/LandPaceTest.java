package test.arryn.satchel.land;

import com.arryn.satchel.common.land.LandPace;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LandPaceTest {

    private static final long SECOND = 1_000_000_000L;

    private final LandPace pace = new LandPace();

    /** Ten chunks a second for {@code seconds} seconds, starting at {@code from}. */
    private void tenASecond(int from, int seconds) {
        pace.tick(from * SECOND, 0);
        for (int i = 1; i <= seconds; i++) pace.tick((from + i) * SECOND, 10);
    }

    private static Optional<Duration> seconds(long seconds) {
        return Optional.of(Duration.ofSeconds(seconds));
    }

    @Test
    void none_until_a_chunk_is_finished() {
        assertEquals(Optional.empty(), pace.estimate(new int[]{100}, 0));
        pace.tick(0, 0);
        pace.tick(SECOND, 0);
        assertEquals(Optional.empty(), pace.estimate(new int[]{100}, 0));
    }

    @Test
    void one_request_alone_has_every_turn() {
        tenASecond(0, 20);
        assertEquals(seconds(10), pace.estimate(new int[]{100}, 0));
    }

    @Test
    void a_small_request_waits_for_twice_its_own() {
        tenASecond(0, 20);
        assertEquals(seconds(2), pace.estimate(new int[]{1000, 500, 10}, 2));
    }

    @Test
    void the_oldest_waits_for_twice_its_own_however_big() {
        tenASecond(0, 20);
        assertEquals(seconds(200), pace.estimate(new int[]{1000, 900, 900}, 0));
    }

    @Test
    void nobody_waits_for_longer_than_all_there_is() {
        tenASecond(0, 20);
        assertEquals(seconds(105), pace.estimate(new int[]{1000, 50}, 0));
    }

    @Test
    void of_equals_the_older_is_counted_first() {
        tenASecond(0, 20);
        assertEquals(seconds(20), pace.estimate(new int[]{900, 100, 100, 900}, 1));
        assertEquals(seconds(40), pace.estimate(new int[]{900, 100, 100, 900}, 2));
    }

    @Test
    void only_the_last_minute_counts() {
        for (int i = 0; i <= 60; i++) pace.tick(i * SECOND, 1000);
        tenASecond(61, 61);
        assertEquals(seconds(10), pace.estimate(new int[]{100}, 0));
    }

    @Test
    void none_after_a_minute_with_nothing_finished() {
        tenASecond(0, 20);
        for (int i = 21; i <= 81; i++) pace.tick(i * SECOND, 0);
        assertEquals(Optional.empty(), pace.estimate(new int[]{100}, 0));
    }

    @Test
    void clearing_forgets() {
        tenASecond(0, 20);
        pace.clear();
        assertEquals(Optional.empty(), pace.estimate(new int[]{100}, 0));
    }
}
