package test.arryn.frontiermode.bosstell.common;

import com.arryn.frontiermode.bosstell.common.CompassLogic;
import com.arryn.frontiermode.bosstell.common.CompassLogic.Refresh;
import com.arryn.frontiermode.bosstell.common.CompassLogic.Sight;
import com.arryn.frontiermode.bosstell.common.CompassLogic.Tap;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * special-compass.md: what a tap and a refresh do with a lock, who sees it, where Intuition points, and how long a way out
 * of the End holds.
 */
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

    // ── Intuition's ring ─────────────────────────────────────────────────────

    @Test
    void the_ring_is_half_the_borders_radius_and_halves_with_each_level_gained_down_to_two_blocks() {
        int[] small = {4, 2, 2, 2, 2};
        int[] large = {31, 15, 7, 3, 2};
        for (int gained = 0; gained <= 4; gained++) {
            assertEquals(small[gained], CompassLogic.ringRadius(gained, 8), "gained " + gained);
            assertEquals(large[gained], CompassLogic.ringRadius(gained, 62), "gained " + gained);
        }
    }

    @Test
    void levels_gained_at_once_count_as_the_same_levels_gained_one_by_one() {
        int oneByOne = CompassLogic.levelsGained(CompassLogic.levelsGained(0, 1, 2), 2, 3);
        assertEquals(2, oneByOne);
        assertEquals(oneByOne, CompassLogic.levelsGained(0, 1, 3));
        assertEquals(4, CompassLogic.levelsGained(1, 2, 5));
        assertEquals(1, CompassLogic.levelsGained(0, 4, 5));
    }

    @Test
    void the_point_is_inside_the_border_and_on_the_ring_with_the_pad_as_far_out_as_a_keepers_ring_goes() {
        RandomSource random = RandomSource.create(5L);
        BlockPos center = new BlockPos(-300, 64, 120);
        for (int radius : new int[]{8, 14, 62, 200}) {
            // The whole radius out, which is as far as keeperRangeMax can be set.
            for (int degree = 0; degree < 360; degree += 15) {
                double angle = Math.toRadians(degree);
                BlockPos pad = center.offset((int) (Math.cos(angle) * radius), 0, (int) (Math.sin(angle) * radius));
                for (int gained = 0; gained <= 4; gained++) {
                    BlockPos point = CompassLogic.ringPoint(random, pad, gained, center, radius);
                    String where = "radius " + radius + ", gained " + gained + ", pad " + pad + ", point " + point;
                    assertTrue(distance(point, center) <= radius, where);
                    int ring = CompassLogic.ringRadius(gained, radius);
                    assertTrue(distance(point, pad) <= ring, where);
                    // A block short of seven eighths of the way out, since a point is cut toward the pad to a whole block.
                    assertTrue(distance(point, pad) >= ring * 7 / 8 - 1.5, where);
                }
            }
        }
    }

    @Test
    void the_point_is_never_the_pad_itself() {
        RandomSource random = RandomSource.create(6L);
        BlockPos pad = new BlockPos(3, 64, -2);
        for (int draw = 0; draw < 2000; draw++) {
            assertTrue(distance(CompassLogic.ringPoint(random, pad, 4, BlockPos.ZERO, 8), pad) >= 1);
        }
    }

    @Test
    void a_pad_outside_its_border_throws() {
        BlockPos center = new BlockPos(0, 64, 0);
        for (int gained = 0; gained <= 4; gained++) {
            int each = gained;
            assertThrows(IllegalStateException.class, () ->
                    CompassLogic.ringPoint(RandomSource.create(1L), new BlockPos(200, 64, 0), each, center, 62));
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
