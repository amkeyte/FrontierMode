package test.arryn.frontiermode.boss.common;

import com.arryn.frontiermode.boss.common.HeldMob;
import com.arryn.frontiermode.boss.common.MobLook;
import com.arryn.frontiermode.core.LandHold;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which chunk is held, when a mob is missing, and when it stands still. */
// see wiki frontiermode/architecture/boss/held-bodies § HeldMob
class HeldMobTest {

    private static final int LIMIT = 2400;

    /** Records every hold and release in order, and says which chunks have their mobs in. */
    private static final class FakeHold implements LandHold {

        final List<String> calls = new ArrayList<>();
        final Set<Long> mobsIn = new HashSet<>();

        @Override
        public boolean isLoaded(long chunk) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean mobsLoaded(long chunk) {
            return mobsIn.contains(chunk);
        }

        @Override
        public void hold(long chunk) {
            calls.add("hold " + chunk);
        }

        @Override
        public void letGo(long chunk) {
            calls.add("let go " + chunk);
        }

        @Override
        public String name() {
            return "test:dimension";
        }
    }

    private final FakeHold hold = new FakeHold();
    private final HeldMob held = new HeldMob(hold);

    @Test
    void the_same_chunk_twice_is_held_once_whether_followed_or_looked_for() {
        held.follow(1, 0);
        held.follow(1, 1);
        held.look(1);
        held.follow(1, 0);
        assertEquals(List.of("hold 1"), hold.calls);
    }

    @Test
    void a_new_chunk_is_held_before_the_old_one_is_let_go() {
        held.follow(1, 0);
        held.follow(2, 1);
        held.look(3);
        assertEquals(List.of("hold 1", "hold 2", "let go 1", "hold 3", "let go 2"), hold.calls);
    }

    @Test
    void a_look_is_loading_until_the_chunks_mobs_are_in_and_missing_after() {
        assertEquals(MobLook.LOADING, held.look(1));
        assertEquals(MobLook.LOADING, held.look(1));
        hold.mobsIn.add(1L);
        assertEquals(MobLook.MISSING, held.look(1));
    }

    @Test
    void a_mob_sent_to_land_still_loading_is_waited_for_there_and_followed_once_it_shows() {
        hold.mobsIn.add(1L);
        held.follow(1, 700);
        // Sent from chunk 1 to chunk 2, which is not in yet, so the game has it out of the level.
        assertEquals(MobLook.LOADING, held.look(2));
        assertEquals(MobLook.LOADING, held.look(2));
        held.follow(2, 700);
        assertEquals(List.of("hold 1", "hold 2", "let go 1"), hold.calls);
    }

    @Test
    void a_chunk_whose_mobs_never_come_answers_missing_in_the_end() {
        for (int i = 1; i < LIMIT; i++) {
            assertEquals(MobLook.LOADING, held.look(1), "look " + i);
        }
        assertEquals(MobLook.MISSING, held.look(1));
    }

    @Test
    void a_follow_or_a_release_in_between_starts_the_count_again() {
        for (int i = 1; i < LIMIT; i++) {
            held.look(1);
        }
        held.follow(1, 0);
        for (int i = 1; i < LIMIT; i++) {
            assertEquals(MobLook.LOADING, held.look(1), "look " + i + " after the follow");
        }
        held.release();
        assertEquals(MobLook.LOADING, held.look(1));
    }

    @Test
    void a_second_release_does_nothing_and_a_follow_after_it_holds_again() {
        held.release();
        assertEquals(List.of(), hold.calls);

        held.follow(1, 0);
        held.release();
        held.release();
        held.follow(1, 1);
        assertEquals(List.of("hold 1", "let go 1", "hold 1"), hold.calls);
    }

    @Test
    void it_is_in_stasis_until_its_clock_first_moves_and_again_whenever_it_stands_still() {
        assertTrue(held.inStasis());
        held.follow(1, 700);
        assertTrue(held.inStasis(), "just loaded");
        held.follow(1, 701);
        assertFalse(held.inStasis());
        held.follow(2, 702);
        assertFalse(held.inStasis(), "walked into another chunk");
        held.follow(2, 702);
        assertTrue(held.inStasis());
        held.follow(2, 703);
        assertFalse(held.inStasis());
    }

    @Test
    void a_mob_that_comes_back_starts_in_stasis_whatever_its_last_clock_was() {
        held.follow(1, 700);
        held.follow(1, 701);
        held.look(1);
        assertTrue(held.inStasis());
        held.follow(1, 0);
        assertTrue(held.inStasis(), "loaded again, with a new clock");

        held.follow(1, 1);
        held.release();
        held.follow(1, 0);
        assertTrue(held.inStasis(), "another mob, after a release");
    }
}
