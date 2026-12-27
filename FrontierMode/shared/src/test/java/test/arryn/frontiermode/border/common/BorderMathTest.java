package test.arryn.frontiermode.border.common;

import com.arryn.frontiermode.border.common.BorderMath;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A placed position is always inside its home Border. */
// see wiki frontiermode/architecture/keeper/creation § Placement
class BorderMathTest {

    private static final int DRAWS = 20_000;

    @Test
    void no_annulus_draw_lands_past_the_outer_radius() {
        RandomSource rng = RandomSource.create(1L);
        BlockPos center = new BlockPos(529, 64, -659);
        for (int radius : new int[]{1, 8, 100}) {
            for (int i = 0; i < DRAWS; i++) {
                BlockPos point = BorderMath.randomPointInAnnulus(rng, center, radius / 2, radius);
                assertEquals(0, BorderMath.distanceOutside(point, center, radius), "radius " + radius + ": " + point);
            }
        }
    }
}
