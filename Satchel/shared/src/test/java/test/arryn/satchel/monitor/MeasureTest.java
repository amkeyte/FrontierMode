package test.arryn.satchel.monitor;

import com.arryn.satchel.common.monitor.Measure;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MeasureTest {

    private static final Measure SEARCH = Measure.named("example:site search");

    @Test
    void a_name_needs_its_module_before_a_colon() {
        assertThrows(IllegalArgumentException.class, () -> Measure.named("site search"));
        assertThrows(IllegalArgumentException.class, () -> Measure.named(":site search"));
        assertThrows(IllegalArgumentException.class, () -> Measure.named("example:"));
    }

    @Test
    void the_work_runs_the_same_with_nothing_watching() {
        AtomicInteger ran = new AtomicInteger();
        SEARCH.run(ran::incrementAndGet);
        assertEquals(42, SEARCH.get(() -> 42));
        SEARCH.count(7);
        assertEquals(1, ran.get());
    }

    @Test
    void an_exception_passes_through_unchanged() {
        IllegalStateException thrown = new IllegalStateException("boom");
        IllegalStateException caught = assertThrows(IllegalStateException.class, () -> SEARCH.run(() -> {
            throw thrown;
        }));
        assertEquals(thrown, caught);
    }
}
