package test.arryn.frontiermode.core;

import com.arryn.frontiermode.core.client.ScaleRefresh;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The client scale refresh's one decision: refresh when the answer is new or changed. */
// see wiki frontiermode/architecture/core § Scale refresh
class ScaleRefreshTest {

    @Test
    void no_answer_yet_is_refreshed_even_at_one() {
        assertTrue(ScaleRefresh.needsRefresh(null, 1.0F));
        assertTrue(ScaleRefresh.needsRefresh(null, 2.5F));
    }

    @Test
    void a_different_answer_is_refreshed() {
        assertTrue(ScaleRefresh.needsRefresh(1.0F, 2.5F));
        assertTrue(ScaleRefresh.needsRefresh(2.5F, 1.0F));
    }

    @Test
    void the_same_answer_is_left_alone() {
        assertFalse(ScaleRefresh.needsRefresh(1.0F, 1.0F));
        assertFalse(ScaleRefresh.needsRefresh(2.5F, 2.5F));
    }
}
