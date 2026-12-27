package test.arryn.frontiermode.keeper.server;

import com.arryn.frontiermode.keeper.server.AmethystGrowth;
import com.arryn.frontiermode.keeper.server.AmethystGrowth.Place;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How a strand of vine runs, when the pieces break and how far they reach, with no level. */
// see wiki frontiermode/architecture/keeper/growth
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
    public void theMostPiecesThereCanBeBreakThreeOrFourATick() {
        int[] broken = new int[13];
        for (int i = 0; i < 39; i++) {
            broken[AmethystGrowth.shatterDelay(i, 39)]++;
        }
        for (int tick = 1; tick <= 12; tick++) {
            assertTrue(broken[tick] == 3 || broken[tick] == 4, broken[tick] + " at tick " + tick);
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

    // ------------------------------------------------------------------
    // A strand of vine
    // ------------------------------------------------------------------

    private static final BlockPos TOP = new BlockPos(-7, 70, 12);

    @Test
    public void aStrandRunsStraightDownToItsLength() {
        Set<Place> places = side(6, Direction.EAST);
        for (int length = 1; length <= 4; length++) {
            assertEquals(down(length), strand(places, Set.of(), length));
        }
    }

    @Test
    public void aStrandEndsAtAMissingPlace() {
        assertEquals(down(3), strand(side(3, Direction.EAST), Set.of(), 4));

        Set<Place> gap = side(6, Direction.EAST);
        gap.remove(new Place(TOP.below(2), Direction.EAST));
        assertEquals(down(2), strand(gap, Set.of(), 4));
    }

    @Test
    public void aStrandEndsAtATakenPlace() {
        assertEquals(down(2), strand(side(6, Direction.EAST), Set.of(TOP.below(2)), 4));
        assertEquals(List.of(), strand(side(6, Direction.EAST), Set.of(TOP), 4));
    }

    @Test
    public void aStrandEndsAtAPlaceThatPointsAnotherWay() {
        Set<Place> places = side(1, Direction.EAST);
        places.add(new Place(TOP.below(), Direction.NORTH));
        assertEquals(down(1), strand(places, Set.of(), 4));

        // In a corner between two logs, a block is a place twice over.
        places.add(new Place(TOP.below(), Direction.EAST));
        assertEquals(down(2), strand(places, Set.of(), 4));
    }

    @Test
    public void aStrandWithNothingUnderItIsOneBlockLong() {
        assertEquals(down(1), strand(side(1, Direction.EAST), Set.of(), 4));
    }

    private static List<BlockPos> strand(Set<Place> places, Set<BlockPos> taken, int length) {
        return AmethystGrowth.strand(new Place(TOP, Direction.EAST), places, taken, length);
    }

    // The places down one side of a trunk of this height.
    private static Set<Place> side(int height, Direction facing) {
        Set<Place> places = new HashSet<>();
        down(height).forEach(pos -> places.add(new Place(pos, facing)));
        return places;
    }

    private static List<BlockPos> down(int blocks) {
        return IntStream.range(0, blocks).mapToObj(TOP::below).toList();
    }
}
