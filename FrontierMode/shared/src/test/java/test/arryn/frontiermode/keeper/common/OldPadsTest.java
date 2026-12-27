package test.arryn.frontiermode.keeper.common;

import com.arryn.frontiermode.keeper.common.OldPads;
import com.arryn.frontiermode.keeper.common.fixture.PadRecord;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which spots are crowded, and which pad a Keeper takes. */
// see wiki frontiermode/architecture/keeper/creation § Placement, § An old pad in reach
class OldPadsTest {

    private static final int RANGE = 10;
    private static final int FAR_EDGE = 100;
    private static final BlockPos BORDER_CENTER = new BlockPos(0, 64, 0);

    /** A pad that is its bare core. */
    private static PadRecord pad(int x, int z, int core) {
        int half = core / 2;
        return new PadRecord(new BlockPos(x, 70, z), new BlockPos(x - half, 70, z - half),
                new BlockPos(x + half, 73, z + half), core, core, false);
    }

    private static OldPads seenBy(boolean milestone, int core, int widest, List<BlockPos> living, Set<BlockPos> ruledOut,
                                  PadRecord... pads) {
        return new OldPads(List.of(pads), living, ruledOut, BORDER_CENTER, FAR_EDGE, RANGE, milestone, core, widest);
    }

    private static OldPads ordinary(PadRecord... pads) {
        return seenBy(false, 3, 5, List.of(), Set.of(), pads);
    }

    // ── which pad is taken ───────────────────────────────────────────────────

    @Test
    void a_pad_just_in_range_is_taken_and_one_just_out_of_range_is_not() {
        PadRecord old = pad(50, 0, 3);
        assertEquals(Optional.of(old), ordinary(old).inReachOf(new BlockPos(40, 64, 0)));
        assertEquals(Optional.empty(), ordinary(old).inReachOf(new BlockPos(39, 64, 0)));
        // As the crow flies, in x and z: 8 and 6 are 10 away, 8 and 7 are not, and the height does not count.
        assertEquals(Optional.of(old), ordinary(old).inReachOf(new BlockPos(42, 200, 6)));
        assertEquals(Optional.empty(), ordinary(old).inReachOf(new BlockPos(42, 70, 7)));
    }

    @Test
    void a_pad_whose_core_is_too_small_is_not_taken_and_a_larger_one_is() {
        BlockPos anchor = new BlockPos(48, 64, 0);
        PadRecord old = pad(50, 0, 5);
        assertEquals(Optional.empty(), seenBy(false, 7, 9, List.of(), Set.of(), old).inReachOf(anchor));
        assertEquals(Optional.of(old), seenBy(false, 5, 9, List.of(), Set.of(), old).inReachOf(anchor));
        assertEquals(Optional.of(old), seenBy(false, 3, 9, List.of(), Set.of(), old).inReachOf(anchor));
    }

    @Test
    void a_pad_a_living_keeper_stands_on_is_not_taken() {
        BlockPos anchor = new BlockPos(48, 64, 0);
        PadRecord old = pad(50, 0, 3);
        assertEquals(Optional.empty(),
                seenBy(false, 3, 5, List.of(new BlockPos(50, 71, 0)), Set.of(), old).inReachOf(anchor));
        assertEquals(Optional.of(old),
                seenBy(false, 3, 5, List.of(new BlockPos(60, 71, 0)), Set.of(), old).inReachOf(anchor));
    }

    @Test
    void a_pad_that_is_ruled_out_is_not_taken() {
        PadRecord old = pad(50, 0, 3);
        OldPads pads = seenBy(false, 3, 5, List.of(), Set.of(old.center()), old);
        assertEquals(Optional.empty(), pads.inReachOf(new BlockPos(48, 64, 0)));
        assertFalse(pads.canTake(old.center()));
        assertTrue(ordinary(old).canTake(old.center()));
    }

    @Test
    void a_pad_past_the_rings_far_edge_is_not_taken() {
        assertEquals(Optional.empty(), ordinary(pad(101, 0, 3)).inReachOf(new BlockPos(98, 64, 0)));
        assertTrue(ordinary(pad(100, 0, 3)).inReachOf(new BlockPos(98, 64, 0)).isPresent());
    }

    @Test
    void a_milestone_keeper_takes_none() {
        PadRecord old = pad(50, 0, 13);
        assertEquals(Optional.empty(),
                seenBy(true, 3, 11, List.of(), Set.of(), old).inReachOf(new BlockPos(50, 64, 0)));
        assertFalse(OldPads.fits(old, true, 3));
    }

    @Test
    void the_nearer_of_two_is_taken_and_the_farther_one_when_the_nearer_cannot_be() {
        BlockPos anchor = new BlockPos(50, 64, 0);
        PadRecord near = pad(54, 0, 3);
        PadRecord far = pad(43, 0, 3);
        assertEquals(Optional.of(near), ordinary(far, near).inReachOf(anchor));
        assertEquals(Optional.of(far),
                seenBy(false, 3, 5, List.of(), Set.of(near.center()), far, near).inReachOf(anchor));
    }

    // ── which spots are crowded ──────────────────────────────────────────────

    @Test
    void a_spot_is_crowded_where_the_widest_pad_would_overlap_an_old_one_or_lie_beside_it() {
        // The old pad reaches x 46 to 54. A milestone Keeper takes none, and its widest pad reaches 5 blocks.
        OldPads pads = seenBy(true, 3, 11, List.of(), Set.of(), pad(50, 0, 9));
        assertTrue(pads.crowded(new BlockPos(50, 64, 0)));
        assertTrue(pads.crowded(new BlockPos(59, 64, 0)), "overlapping by a row");
        assertTrue(pads.crowded(new BlockPos(60, 64, 0)), "side by side");
        assertFalse(pads.crowded(new BlockPos(61, 64, 0)), "one block between");
        assertTrue(pads.crowded(new BlockPos(40, 64, -10)), "corner to corner");
        assertFalse(pads.crowded(new BlockPos(40, 64, -11)));
        assertFalse(pads.crowded(new BlockPos(39, 64, 0)));
    }

    @Test
    void a_spot_is_not_crowded_where_the_old_pad_would_be_taken() {
        PadRecord old = pad(50, 0, 3);
        BlockPos beside = new BlockPos(52, 64, 0);
        assertFalse(ordinary(old).crowded(beside));
        assertTrue(seenBy(false, 3, 5, List.of(), Set.of(old.center()), old).crowded(beside), "ruled out");
        assertTrue(seenBy(false, 5, 7, List.of(), Set.of(), old).crowded(beside), "too small");
    }

    @Test
    void with_no_pads_nothing_is_crowded() {
        assertFalse(ordinary().crowded(BORDER_CENTER));
        assertEquals(Optional.empty(), ordinary().inReachOf(BORDER_CENTER));
    }
}
