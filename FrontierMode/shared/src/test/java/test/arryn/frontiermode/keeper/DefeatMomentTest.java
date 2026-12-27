package test.arryn.frontiermode.keeper;

import com.arryn.frontiermode.keeper.DefeatMoment;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How many particles each layer of the burst sends, and the floors that keep a small body's burst seen. */
// see wiki frontiermode/architecture/keeper/defeat § The fall: burst and chime
class DefeatMomentTest {

    @Test
    void a_small_body_or_none_is_sized_as_a_zombie() {
        // No body reads as surface 0, and a rabbit's is far under 6: both are sized by MIN_SURFACE, 6.0.
        assertEquals(18, DefeatMoment.count(3.0, 48, 0.0));
        assertEquals(18, DefeatMoment.count(3.0, 48, 1.2));
        assertEquals(24, DefeatMoment.count(4.0, 240, 0.0));
        assertEquals(6, DefeatMoment.count(1.0, 60, 0.0));
    }

    @Test
    void a_bigger_body_sends_more_until_the_layers_cap() {
        // A level 5 Keeper, 1.2 x 3.9: surface 20.16.
        double surface = 20.16;
        assertEquals(48, DefeatMoment.count(3.0, 48, surface));
        assertEquals(81, DefeatMoment.count(4.0, 240, surface));
        assertEquals(21, DefeatMoment.count(1.0, 60, surface));
        assertTrue(DefeatMoment.count(4.0, 240, surface) > DefeatMoment.count(4.0, 240, 10.0));
    }

    @Test
    void no_layer_goes_over_its_cap() {
        assertEquals(48, DefeatMoment.count(3.0, 48, 5000.0));
        assertEquals(240, DefeatMoment.count(4.0, 240, 5000.0));
        assertEquals(60, DefeatMoment.count(1.0, 60, 5000.0));
    }

    @Test
    void a_half_size_is_never_under_half_a_block() {
        assertEquals(0.5, DefeatMoment.half(0.0));
        assertEquals(0.5, DefeatMoment.half(0.6));
        assertEquals(0.6, DefeatMoment.half(1.2), 1e-9);
        assertEquals(1.95, DefeatMoment.half(3.9), 1e-9);
    }
}
