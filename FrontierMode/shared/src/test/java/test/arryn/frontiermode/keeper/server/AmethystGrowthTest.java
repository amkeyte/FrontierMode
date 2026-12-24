package test.arryn.frontiermode.keeper.server;

import com.arryn.frontiermode.keeper.server.AmethystGrowth;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** When the amethyst growth's pieces break, and how far they reach (keeper/growth.md), with no level. */
public class AmethystGrowthTest {

    @Test
    public void thePiecesBreakOneAfterAnotherAndAreGoneByTheTwelfthTick() {
        for (int pieces = 1; pieces <= 60; pieces++) {
            assertEquals(1, AmethystGrowth.shatterDelay(0, pieces));
            for (int i = 1; i < pieces; i++) {
                assertTrue(AmethystGrowth.shatterDelay(i, pieces) >= AmethystGrowth.shatterDelay(i - 1, pieces));
            }
            assertTrue(AmethystGrowth.shatterDelay(pieces - 1, pieces) <= 12, pieces + " pieces");
        }
    }

    @Test
    public void allTwentyFourPiecesBreakTwoATick() {
        for (int i = 0; i < 24; i++) {
            assertEquals(1 + i / 2, AmethystGrowth.shatterDelay(i, 24));
        }
    }

    @Test
    public void theReachIsTenBlocksOnEveryAxis() {
        BlockPos center = new BlockPos(100, 64, -40);
        assertTrue(AmethystGrowth.isWithinReach(center, center.offset(10, -10, 10)));
        assertFalse(AmethystGrowth.isWithinReach(center, center.offset(11, 0, 0)));
        assertFalse(AmethystGrowth.isWithinReach(center, center.offset(0, 11, 0)));
        assertFalse(AmethystGrowth.isWithinReach(center, center.offset(0, 0, -11)));
    }
}
