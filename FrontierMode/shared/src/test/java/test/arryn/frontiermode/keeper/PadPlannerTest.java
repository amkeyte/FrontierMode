package test.arryn.frontiermode.keeper;

import com.arryn.frontiermode.keeper.PadPlanner;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The pad's shape rules (keeper/pad.md § Shape), rolled with no level. */
public class PadPlannerTest {

    private static final int ROLLS = 500;

    private static final List<PadPlanner.Kit> BANK = List.of(
            new PadPlanner.Kit("one", 1, 1), new PadPlanner.Kit("wide", 3, 2), new PadPlanner.Kit("deep", 4, 4),
            new PadPlanner.Kit("huge", 6, 6));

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
    public void theWidestIsTheCoreWithTheDeepestKitThatFitsOnBothSides() {
        assertEquals(3 + 2 * 4, PadPlanner.widest(3, BANK), "huge would make it 15 wide");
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
    public void kitsKeepTheCoreClearAndNeverOverlap() {
        RandomSource random = RandomSource.create(1L);
        for (int roll = 0; roll < ROLLS; roll++) {
            int core = 3 + 2 * random.nextInt(4);
            PadPlanner.Plan plan = PadPlanner.plan(core, ANY, BANK, random);
            int[][] taken = new int[plan.west() + plan.east() + 1][plan.north() + plan.south() + 1];
            for (PadPlanner.Placed placed : plan.kits()) {
                boolean west = placed.corner().name().endsWith("WEST");
                boolean north = placed.corner().name().startsWith("NORTH");
                for (int i = 0; i < placed.kit().xSize(); i++) {
                    for (int j = 0; j < placed.kit().zSize(); j++) {
                        int x = west ? i : taken.length - 1 - i;
                        int z = north ? j : taken[0].length - 1 - j;
                        assertEquals(0, taken[x][z]++, "two kits on one cell: " + plan);
                        assertTrue(Math.abs(x - plan.west()) > core / 2 || Math.abs(z - plan.north()) > core / 2,
                                "a kit inside the core: " + plan);
                    }
                }
            }
        }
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
