package test.arryn.frontiermode.keeper;

import com.arryn.frontiermode.keeper.PadPlanner;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The pad's shape rules, rolled with no level. */
// see wiki frontiermode/architecture/keeper/pad § Shape: plan, then build
public class PadPlannerTest {

    private static final int ROLLS = 500;

    private static final List<PadPlanner.Kit> BANK = List.of(
            new PadPlanner.Kit("post", 1, 1, 1), new PadPlanner.Kit("wide", 3, 2, 2),
            new PadPlanner.Kit("huge_post", 4, 4, 3), new PadPlanner.Kit("set_apart", 2, 2, 4),
            new PadPlanner.Kit("too_far", 5, 5, 6));

    private static final PadPlanner.Tier ANY = new PadPlanner.Tier(List.of(1, 1, 1, 1, 1), 3);
    private static final PadPlanner.Tier FOUR = new PadPlanner.Tier(List.of(0, 0, 0, 0, 1), 3);

    @Test
    public void coreSideIsOddAndWithinItsBounds() {
        assertEquals(3, PadPlanner.coreSide(0.4F, 3));
        assertEquals(5, PadPlanner.coreSide(0.4F, 5));
        assertEquals(3, PadPlanner.coreSide(2.0F, 3));
        assertEquals(5, PadPlanner.coreSide(2.1F, 3));
        assertEquals(13, PadPlanner.coreSide(40.0F, 3));
    }

    @Test
    public void theWidestIsTheCoreWithTheLargestPushThatFitsOnBothSides() {
        assertEquals(3 + 2 * 4, PadPlanner.widest(3, BANK), "too_far would make it 15 wide");
        assertEquals(7 + 2 * 3, PadPlanner.widest(7, BANK));
        assertEquals(13, PadPlanner.widest(13, BANK));
        assertEquals(5, PadPlanner.widest(5, List.of()));

        RandomSource random = RandomSource.create(7L);
        for (int roll = 0; roll < ROLLS; roll++) {
            int core = 3 + 2 * random.nextInt(6);
            assertTrue(PadPlanner.plan(core, FOUR, BANK, random).width() <= PadPlanner.widest(core, BANK));
        }
    }

    @Test
    public void kitsKeepToTheirFloorAndShareTheMiddleRowAlone() {
        RandomSource random = RandomSource.create(1L);
        for (int roll = 0; roll < 20 * ROLLS; roll++) {
            int core = 3 + 2 * random.nextInt(5);
            List<PadPlanner.Kit> bank = List.of(anyKit(core, random), anyKit(core, random), anyKit(core, random));
            PadPlanner.Plan plan = PadPlanner.plan(core, ANY, bank, random);
            assertTrue(plan.width() <= PadPlanner.MAX_WIDTH, plan.toString());

            int[][] taken = cells(plan);
            for (int x = 0; x < taken.length; x++) {
                for (int z = 0; z < taken[0].length; z++) {
                    assertTrue(taken[x][z] <= 1 || x == plan.west() || z == plan.north(),
                            "two kits on one cell off the middle row: " + plan);
                }
            }
        }
    }

    @Test
    public void aQuarterRingReachesTheMiddleFromAllFourCorners() {
        PadPlanner.Kit quarter = new PadPlanner.Kit("quarter", 7, 7, 4);
        PadPlanner.Plan plan = PadPlanner.plan(5, FOUR, List.of(quarter), RandomSource.create(4L));

        assertEquals(List.of(6, 6, 6, 6, 13),
                List.of(plan.west(), plan.east(), plan.north(), plan.south(), plan.width()));
        int[][] taken = cells(plan);
        for (int x = 0; x < 13; x++) {
            for (int z = 0; z < 13; z++) {
                assertEquals((x == 6 ? 2 : 1) * (z == 6 ? 2 : 1), taken[x][z], "at " + x + ", " + z);
            }
        }
        assertTrue(PadPlanner.keepsToItsHalf(5, quarter));
        assertFalse(PadPlanner.keepsToItsHalf(3, quarter), "a ring closes on one core size alone");
    }

    // A kit the pad file would take in a tier whose smallest core is this one.
    private static PadPlanner.Kit anyKit(int core, RandomSource random) {
        int push = random.nextInt((PadPlanner.MAX_WIDTH - core) / 2 + 1);
        int most = (core + 1) / 2 + push;
        PadPlanner.Kit kit = new PadPlanner.Kit("any", 1 + random.nextInt(most), 1 + random.nextInt(most), push);
        assertTrue(PadPlanner.keepsToItsHalf(core, kit) && PadPlanner.fits(core, kit), kit.toString());
        return kit;
    }

    // How many kits stand on each cell of the plan's floor, each flush in its outer corner. A kit past the floor's edge
    // is out of the array.
    private static int[][] cells(PadPlanner.Plan plan) {
        int[][] taken = new int[plan.west() + plan.east() + 1][plan.north() + plan.south() + 1];
        for (PadPlanner.Placed placed : plan.kits()) {
            boolean west = placed.corner().name().endsWith("WEST");
            boolean north = placed.corner().name().startsWith("NORTH");
            for (int i = 0; i < placed.kit().xSize(); i++) {
                for (int j = 0; j < placed.kit().zSize(); j++) {
                    taken[west ? i : taken.length - 1 - i][north ? j : taken[0].length - 1 - j]++;
                }
            }
        }
        return taken;
    }

    @Test
    public void aSideWithNoPostHasOnlyTheCore() {
        RandomSource random = RandomSource.create(2L);
        for (int roll = 0; roll < ROLLS; roll++) {
            PadPlanner.Plan plan = PadPlanner.plan(5, ANY, BANK, random);
            boolean west = plan.kits().stream().anyMatch(p -> p.corner().name().endsWith("WEST"));
            boolean north = plan.kits().stream().anyMatch(p -> p.corner().name().startsWith("NORTH"));
            if (!west) {
                assertEquals(2, plan.west());
            }
            if (!north) {
                assertEquals(2, plan.north());
            }
        }
        PadPlanner.Plan bare = PadPlanner.plan(5, new PadPlanner.Tier(List.of(1, 0, 0, 0, 0), 3), BANK, random);
        assertEquals(List.of(2, 2, 2, 2, 5),
                List.of(bare.west(), bare.east(), bare.north(), bare.south(), bare.width()));
    }

    @Test
    public void noPadIsWiderThanThirteen() {
        RandomSource random = RandomSource.create(3L);
        for (int core = 3; core <= PadPlanner.MAX_WIDTH; core += 2) {
            for (int roll = 0; roll < ROLLS; roll++) {
                PadPlanner.Plan plan = PadPlanner.plan(core, FOUR, BANK, random);
                assertTrue(plan.width() <= PadPlanner.MAX_WIDTH, plan.toString());
                assertTrue(plan.west() + plan.east() + 1 <= PadPlanner.MAX_WIDTH, plan.toString());
                assertTrue(plan.north() + plan.south() + 1 <= PadPlanner.MAX_WIDTH, plan.toString());
            }
        }
    }
}
