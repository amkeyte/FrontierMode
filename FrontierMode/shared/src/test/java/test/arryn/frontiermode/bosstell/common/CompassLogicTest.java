package test.arryn.frontiermode.bosstell.common;

import com.arryn.frontiermode.bosstell.common.CompassLogic;
import com.arryn.frontiermode.bosstell.common.CompassLogic.EnchantCount;
import com.arryn.frontiermode.bosstell.common.CompassLogic.Refresh;
import com.arryn.frontiermode.bosstell.common.CompassLogic.RingNumbers;
import com.arryn.frontiermode.bosstell.common.CompassLogic.Sight;
import com.arryn.frontiermode.bosstell.common.CompassLogic.Tap;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What a tap and a refresh do with a lock, who sees it, how many enchants a compass has had, where Intuition points,
 * and how long a way out of the End holds.
 */
// see wiki frontiermode/architecture/special-compass
class CompassLogicTest {

    private static final int NONE = CompassLogic.NO_ENCHANT;
    private static final int RESONANCE = CompassLogic.RESONANCE;
    private static final int[] ENCHANTS = {1, 2, 3, 4, 5, RESONANCE};
    private static final boolean[] EITHER = {false, true};

    private static final OptionalInt NO_LOCK = OptionalInt.empty();

    private static OptionalInt under(int enchant) {
        return OptionalInt.of(enchant);
    }

    // ── the tap: the design's table, row by row ──────────────────────────────

    @Test
    void a_plain_compass_retunes_for_anyone_locked_or_not_and_whether_its_keeper_lives_or_not() {
        for (boolean toFind : EITHER) {
            assertEquals(Tap.RETUNE, CompassLogic.tap(NONE, NO_LOCK, false, false, toFind));
            for (boolean anothers : EITHER) {
                for (boolean alive : EITHER) {
                    assertEquals(Tap.RETUNE, CompassLogic.tap(NONE, under(NONE), anothers, alive, toFind));
                }
            }
        }
    }

    @Test
    void an_enchanted_compass_whose_keeper_lives_is_left_alone_for_its_owner_and_retunes_for_another() {
        for (int enchant : ENCHANTS) {
            for (boolean toFind : EITHER) {
                String what = "enchant " + enchant + ", a Keeper to find " + toFind;
                assertEquals(Tap.LEAVE_ALONE, CompassLogic.tap(enchant, under(enchant), false, true, toFind), what);
                assertEquals(Tap.RETUNE, CompassLogic.tap(enchant, under(enchant), true, true, toFind), what);
            }
        }
    }

    @Test
    void an_enchanted_compass_whose_keeper_has_fallen_retunes_for_anyone() {
        for (int enchant : ENCHANTS) {
            for (boolean toFind : EITHER) {
                String what = "enchant " + enchant + ", a Keeper to find " + toFind;
                assertEquals(Tap.RETUNE, CompassLogic.tap(enchant, under(enchant), false, false, toFind), what);
                assertEquals(Tap.RETUNE, CompassLogic.tap(enchant, under(enchant), true, false, toFind), what);
            }
        }
    }

    @Test
    void an_enchant_about_to_find_its_keeper_is_left_alone_unless_the_lock_is_anothers() {
        // On a fresh compass, on a pad lock, and on a level up.
        for (int enchant : ENCHANTS) {
            assertEquals(Tap.LEAVE_ALONE, CompassLogic.tap(enchant, NO_LOCK, false, false, true), "enchant " + enchant);
        }
        for (boolean alive : EITHER) {
            for (int enchant : ENCHANTS) {
                assertEquals(Tap.LEAVE_ALONE, CompassLogic.tap(enchant, under(NONE), false, alive, true));
                assertEquals(Tap.RETUNE, CompassLogic.tap(enchant, under(NONE), true, alive, true));
            }
            for (int level = 2; level <= 5; level++) {
                assertEquals(Tap.LEAVE_ALONE, CompassLogic.tap(level, under(level - 1), false, alive, true));
                assertEquals(Tap.RETUNE, CompassLogic.tap(level, under(level - 1), true, alive, true));
            }
        }
    }

    @Test
    void with_no_keeper_to_find_an_enchant_still_to_search_retunes_unless_its_own_keeper_lives() {
        for (int enchant : ENCHANTS) {
            assertEquals(Tap.RETUNE, CompassLogic.tap(enchant, NO_LOCK, false, false, false), "enchant " + enchant);
            assertEquals(Tap.RETUNE, CompassLogic.tap(enchant, under(NONE), false, false, false), "enchant " + enchant);
            assertEquals(Tap.LEAVE_ALONE, CompassLogic.tap(enchant, under(NONE), false, true, false));
        }
        for (int level = 2; level <= 5; level++) {
            assertEquals(Tap.RETUNE, CompassLogic.tap(level, under(level - 1), false, false, false), "level " + level);
            assertEquals(Tap.LEAVE_ALONE, CompassLogic.tap(level, under(level - 1), false, true, false));
        }
    }

    // ── the refresh ──────────────────────────────────────────────────────────

    @Test
    void every_pair_of_enchants_gives_its_refresh() {
        for (int now : new int[]{NONE, 1, 2, 3, 4, 5, RESONANCE}) {
            for (boolean owners : new boolean[]{false, true}) {
                for (boolean alive : new boolean[]{false, true}) {
                    assertEquals(now == NONE ? Refresh.KEEP : Refresh.SEARCH,
                            CompassLogic.refresh(now, NO_LOCK, owners, alive), "now " + now);
                    for (int locked : new int[]{NONE, 1, 2, 3, 4, 5, RESONANCE}) {
                        boolean higher = now > locked && locked >= 1;
                        Refresh expected = now == locked ? Refresh.KEEP
                                : now == NONE ? Refresh.GO_BLANK
                                : higher && owners && alive ? Refresh.LEVEL_UP : Refresh.SEARCH;
                        assertEquals(expected, CompassLogic.refresh(now, under(locked), owners, alive),
                                "now " + now + ", locked " + locked + ", owner " + owners + ", alive " + alive);
                    }
                }
            }
        }
    }

    @Test
    void a_pad_lock_a_lower_level_and_either_enchantment_for_the_other_search_for_an_owner_whose_keeper_lives() {
        assertEquals(Refresh.SEARCH, CompassLogic.refresh(1, under(NONE), true, true));
        assertEquals(Refresh.SEARCH, CompassLogic.refresh(2, under(3), true, true));
        assertEquals(Refresh.SEARCH, CompassLogic.refresh(RESONANCE, under(5), true, true));
        assertEquals(Refresh.SEARCH, CompassLogic.refresh(5, under(RESONANCE), true, true));
        assertEquals(Refresh.LEVEL_UP, CompassLogic.refresh(4, under(1), true, true));
    }

    @Test
    void a_level_past_five_is_five() {
        for (int level = NONE; level <= 5; level++) {
            assertEquals(level, CompassLogic.intuition(level));
        }
        assertEquals(5, CompassLogic.intuition(6));
        assertEquals(5, CompassLogic.intuition(255));
    }

    @Test
    void every_lock_is_followed_but_one_made_under_intuition() {
        assertTrue(CompassLogic.isFollowed(NONE));
        assertTrue(CompassLogic.isFollowed(RESONANCE));
        for (int level = 1; level <= 5; level++) {
            assertFalse(CompassLogic.isFollowed(level));
        }
    }

    // ── who sees it ──────────────────────────────────────────────────────────

    @Test
    void its_owner_sees_a_lock_another_player_sees_that_it_is_anothers_and_nobody_sees_one_that_is_not_there() {
        UUID owner = UUID.randomUUID();
        assertEquals(Sight.OWN, CompassLogic.sight(Optional.of(owner), owner));
        assertEquals(Sight.ANOTHERS, CompassLogic.sight(Optional.of(owner), UUID.randomUUID()));
        assertEquals(Sight.NOTHING, CompassLogic.sight(Optional.empty(), owner));
    }

    // ── the enchants a compass has had ───────────────────────────────────────

    private static Optional<EnchantCount> countAfter(int... enchants) {
        Optional<EnchantCount> count = Optional.empty();
        for (int enchant : enchants) {
            count = CompassLogic.counted(count, enchant);
        }
        return count;
    }

    private static Optional<EnchantCount> count(int enchants, int level) {
        return Optional.of(new EnchantCount(enchants, level));
    }

    @Test
    void without_intuition_there_is_no_count() {
        for (int enchant : new int[]{NONE, RESONANCE}) {
            assertEquals(Optional.empty(), CompassLogic.counted(Optional.empty(), enchant));
            assertEquals(Optional.empty(), CompassLogic.counted(count(3, 4), enchant));
        }
    }

    @Test
    void the_level_last_counted_leaves_the_count_as_it_was() {
        for (int level = 1; level <= 5; level++) {
            for (int enchants = 1; enchants <= level; enchants++) {
                assertEquals(count(enchants, level), CompassLogic.counted(count(enchants, level), level));
            }
        }
    }

    @Test
    void a_first_enchant_is_one_and_a_higher_level_is_one_more_however_far_it_jumps() {
        for (int level = 1; level <= 5; level++) {
            assertEquals(count(1, level), countAfter(level));
            for (int higher = level + 1; higher <= 5; higher++) {
                assertEquals(count(2, higher), countAfter(level, higher));
            }
        }
        assertEquals(count(5, 5), countAfter(1, 2, 3, 4, 5));
        assertEquals(count(2, 4), countAfter(1, 4));
        assertEquals(count(3, 5), countAfter(1, 1, 4, 4, 4, 5));
    }

    @Test
    void a_lower_level_and_an_enchant_after_the_last_was_taken_off_start_over() {
        assertEquals(count(1, 2), countAfter(1, 2, 3, 2));
        assertEquals(count(1, 4), countAfter(1, 2, 3, NONE, 4));
        assertEquals(count(1, 4), countAfter(1, 2, 3, RESONANCE, 4));
    }

    @Test
    void a_count_is_never_outside_one_to_five() {
        assertEquals(1, new EnchantCount(0, 3).enchants());
        assertEquals(1, new EnchantCount(-7, 3).enchants());
        assertEquals(5, new EnchantCount(99, 3).enchants());
        assertEquals(count(5, 4), CompassLogic.counted(count(99, 3), 4));
    }

    // ── Intuition's ring ─────────────────────────────────────────────────────

    // The defaults of BossTellRules, whose Tunables read as floats and widen to doubles.
    private static final RingNumbers DEFAULTS = numbers(10, 0.4f, 0.3f, 0.2f, 0.1f);

    private static RingNumbers numbers(int blocksPerLevel, float second, float third, float fourth, float fifth) {
        return new RingNumbers(blocksPerLevel, List.of((double) second, (double) third, (double) fourth, (double) fifth));
    }

    @Test
    void the_rings_are_the_designs_table_to_within_a_block() {
        // The Keeper's level, its Border's radius, and the ring at each enchant.
        int[][] table = {
                {10, 41, 41, 33, 27, 23, 20},
                {15, 118, 118, 94, 77, 65, 59},
                {16, 178, 178, 142, 116, 98, 89},
                {20, 340, 340, 272, 221, 187, 170},
                {21, 510, 510, 390, 300, 240, 210},
                {25, 975, 975, 685, 468, 322, 250},
                {26, 1463, 1463, 982, 621, 380, 260},
        };
        for (int[] row : table) {
            for (int enchants = 1; enchants <= 5; enchants++) {
                int ring = CompassLogic.ringRadius(enchants, row[0], row[1], DEFAULTS);
                assertTrue(Math.abs(ring - row[enchants + 1]) <= 1,
                        "level " + row[0] + ", enchants " + enchants + ": " + ring + ", not " + row[enchants + 1]);
            }
        }
    }

    @Test
    void the_ring_is_never_under_two_blocks() {
        for (int radius = 1; radius <= 5; radius++) {
            for (int enchants = 1; enchants <= 5; enchants++) {
                int ring = CompassLogic.ringRadius(enchants, 1, radius, DEFAULTS);
                assertTrue(ring >= 2 && ring <= Math.max(2, radius), "radius " + radius + ", ring " + ring);
            }
        }
    }

    @Test
    void the_ring_goes_by_the_enchants_and_not_by_the_level_they_reached() {
        // Two enchants each, and so one ring, though the compass is at II, at III, at IV and at V.
        int ring = CompassLogic.ringRadius(2, 16, 178, DEFAULTS);
        for (int level = 2; level <= 5; level++) {
            int enchants = countAfter(1, level).orElseThrow().enchants();
            assertEquals(ring, CompassLogic.ringRadius(enchants, 16, 178, DEFAULTS));
        }
        assertTrue(CompassLogic.ringRadius(countAfter(1, 2, 3, 4).orElseThrow().enchants(), 16, 178, DEFAULTS) < ring);
    }

    @Test
    void every_number_at_either_end_of_its_range_keeps_the_ring_between_the_closest_and_the_full_radius() {
        for (int blocks : new int[]{1, 10, 100}) {
            // Each step at 0 and at 1, in every combination, so all four at 1 too.
            for (int ends = 0; ends < 16; ends++) {
                RingNumbers numbers = numbers(blocks, ends & 1, ends >> 1 & 1, ends >> 2 & 1, ends >> 3 & 1);
                for (int[] keeper : new int[][]{{1, 5}, {5, 14}, {16, 178}, {26, 1463}}) {
                    int radius = keeper[1];
                    double closest = Math.min(radius / 2.0, blocks * keeper[0]);
                    int before = radius;
                    for (int enchants = 1; enchants <= 5; enchants++) {
                        int ring = CompassLogic.ringRadius(enchants, keeper[0], radius, numbers);
                        String where = "radius " + radius + ", enchants " + enchants + ", " + numbers + ": " + ring;
                        assertTrue(ring <= before, where);
                        assertTrue(ring >= Math.max(2, closest - 0.5), where);
                        before = ring;
                    }
                }
            }
        }
    }

    @Test
    void a_step_is_wanted_for_each_enchant_after_the_first() {
        assertThrows(IllegalArgumentException.class, () -> new RingNumbers(10, List.of(0.4, 0.3, 0.2)));
    }

    @Test
    void the_point_is_inside_the_border_and_on_the_ring_with_the_pad_anywhere_in_it() {
        RandomSource random = RandomSource.create(5L);
        BlockPos center = new BlockPos(-300, 64, 120);
        // A Keeper's level and its Border's radius.
        for (int[] keeper : new int[][]{{1, 1}, {1, 2}, {1, 5}, {5, 14}, {10, 41}, {16, 178}, {26, 1463}}) {
            int radius = keeper[1];
            // In the middle, as far out as a Keeper stands, and on the very edge.
            for (double out : new double[]{0.0, 0.9, 1.0}) {
                for (int degree = 0; degree < 360; degree += 15) {
                    double angle = Math.toRadians(degree);
                    BlockPos pad = center.offset((int) (Math.cos(angle) * out * radius), 0,
                            (int) (Math.sin(angle) * out * radius));
                    for (int enchants = 1; enchants <= 5; enchants++) {
                        int ring = CompassLogic.ringRadius(enchants, keeper[0], radius, DEFAULTS);
                        for (int draw = 0; draw < 20; draw++) {
                            BlockPos point = CompassLogic.ringPoint(random, pad, ring, center, radius);
                            String where = "radius " + radius + ", ring " + ring + ", pad " + pad + ", point " + point;
                            assertTrue(distance(point, center) <= radius, where);
                            assertTrue(distance(point, pad) <= ring, where);
                            // Up to a block and a half short of the band, since a point is cut toward the pad to a whole block.
                            assertTrue(distance(point, pad) >= Math.max(1, ring * 15 / 16 - 1.5), where);
                        }
                    }
                }
            }
        }
    }

    @Test
    void a_level_up_never_points_farther_off_than_the_ring_before_it_give_or_take_a_block() {
        for (int[] keeper : new int[][]{{10, 41}, {15, 118}, {16, 178}, {20, 340}, {21, 510}, {25, 975}, {26, 1463}}) {
            for (int enchants = 1; enchants <= 4; enchants++) {
                int innerEdge = CompassLogic.ringRadius(enchants, keeper[0], keeper[1], DEFAULTS) * 15 / 16;
                int next = CompassLogic.ringRadius(enchants + 1, keeper[0], keeper[1], DEFAULTS);
                assertTrue(next <= innerEdge + 1, "level " + keeper[0] + ", enchants " + enchants + ": " + next
                        + " against " + innerEdge);
            }
        }
    }

    @Test
    void the_point_is_never_the_pad_itself() {
        RandomSource random = RandomSource.create(6L);
        BlockPos pad = new BlockPos(3, 64, -2);
        for (int draw = 0; draw < 2000; draw++) {
            assertTrue(distance(CompassLogic.ringPoint(random, pad, 2, BlockPos.ZERO, 8), pad) >= 1);
        }
    }

    @Test
    void a_pad_outside_its_border_throws() {
        BlockPos center = new BlockPos(0, 64, 0);
        for (int enchants = 1; enchants <= 5; enchants++) {
            int ring = CompassLogic.ringRadius(enchants, 12, 62, DEFAULTS);
            assertThrows(IllegalStateException.class, () ->
                    CompassLogic.ringPoint(RandomSource.create(1L), new BlockPos(200, 64, 0), ring, center, 62));
        }
    }

    // ── the way out of the End ───────────────────────────────────────────────

    @Test
    void a_way_out_holds_while_its_holder_is_in_the_end_and_on_its_side_of_the_line() {
        BlockPos exitPortal = BlockPos.ZERO;
        BlockPos gateway = new BlockPos(-674, 0, -865);
        BlockPos onMainIsland = new BlockPos(90, 70, -40);
        BlockPos onOuterIslands = new BlockPos(1200, 60, 300);

        assertFalse(CompassLogic.isWayOutUsedUp(true, onMainIsland, exitPortal));
        assertFalse(CompassLogic.isWayOutUsedUp(true, onOuterIslands, gateway));
        assertTrue(CompassLogic.isWayOutUsedUp(true, onOuterIslands, exitPortal));
        assertTrue(CompassLogic.isWayOutUsedUp(true, onMainIsland, gateway));
        // In the Overworld or the Nether, whatever the holder's coordinates are.
        for (BlockPos holder : new BlockPos[]{onMainIsland, onOuterIslands}) {
            assertTrue(CompassLogic.isWayOutUsedUp(false, holder, exitPortal));
            assertTrue(CompassLogic.isWayOutUsedUp(false, holder, gateway));
        }
    }

    @Test
    void the_main_island_ends_at_512_blocks_from_the_center_at_any_height() {
        assertTrue(CompassLogic.isOnMainIsland(new BlockPos(512, 200, 0)));
        assertFalse(CompassLogic.isOnMainIsland(new BlockPos(513, 0, 0)));
        assertFalse(CompassLogic.isOnMainIsland(new BlockPos(-400, 60, 400)));
    }

    private static double distance(BlockPos a, BlockPos b) {
        return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
    }
}
