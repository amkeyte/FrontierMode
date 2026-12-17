package test.arryn.satchel.monitor;

import com.arryn.satchel.common.monitor.GameSections;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/**
 * The wait hooks run on every game task loop's thread, the sound thread among them, from before any config is
 * loaded and before Satchel has a foundation. A hook that throws kills that thread, and the game hangs waiting on it.
 */
class GameSectionsTest {

    @Test
    void the_wait_hooks_do_nothing_and_throw_nothing_before_satchel_has_a_server() {
        assertDoesNotThrow(() -> {
            GameSections.holdBegin();
            GameSections.holdEnd();
            GameSections.sleepBegin();
            GameSections.sleepEnd();
        });
    }
}
