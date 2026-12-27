package test.arryn.frontiermode.core;

import com.arryn.frontiermode.core.ProjectileJoining;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which joins the arrow's refresh answers: a fresh join on a server level, no other. */
// see wiki frontiermode/architecture/core § Arrow scale
class ProjectileJoiningTest {

    @Test
    void a_fresh_server_join_passes() {
        assertTrue(ProjectileJoining.passes(false, false));
    }

    @Test
    void a_load_from_disk_is_left_alone() {
        assertFalse(ProjectileJoining.passes(true, false));
    }

    @Test
    void a_client_join_is_left_alone() {
        assertFalse(ProjectileJoining.passes(false, true));
        assertFalse(ProjectileJoining.passes(true, true));
    }
}
