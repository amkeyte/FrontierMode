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

/** special-compass.md: what a tap and a refresh do with a lock, who sees it, and where Intuition points. */
class CompassLogicTest {

    private static final int NONE = CompassLogic.NO_ENCHANT;
    private static final int RESONANCE = CompassLogic.RESONANCE;
    private static final int[] ENCHANTS = {1, 2, 3, RESONANCE};

    private static final OptionalInt NO_LOCK = OptionalInt.empty();

    private static OptionalInt under(int enchant) {
        return OptionalInt.of(enchant);
    }

    // ── the tap: the design's table, row by row ──────────────────────────────

    @Test
    void a_plain_compass_retunes_for_anyone_locked_or_not_and_whether_its_keeper_lives_or_not() {
        assertEquals(Tap.RETUNE, CompassLogic.tap(NONE, NO_LOCK, false, false));
        for (boolean anothers : new boolean[]{false, true}) {
            for (boolean alive : new boolean[]{false, true}) {
                assertEquals(Tap.RETUNE, CompassLogic.tap(NONE, under(NONE), anothers, alive));
            }
        }
    }

    @Test
    void an_enchanted_compass_whose_keeper_lives_is_left_alone_for_its_owner_and_retunes_for_another() {
        for (int enchant : ENCHANTS) {
            assertEquals(Tap.LEAVE_ALONE, CompassLogic.tap(enchant, under(enchant), false, true), "enchant " + enchant);
            assertEquals(Tap.RETUNE, CompassLogic.tap(enchant, under(enchant), true, true), "enchant " + enchant);
        }
    }

    @Test
    void an_enchanted_compass_whose_keeper_has_fallen_retunes_for_anyone() {
        for (int enchant : ENCHANTS) {
            assertEquals(Tap.RETUNE, CompassLogic.tap(enchant, under(enchant), false, false), "enchant " + enchant);
            assertEquals(Tap.RETUNE, CompassLogic.tap(enchant, under(enchant), true, false), "enchant " + enchant);
        }
    }

    @Test
    void an_enchant_whose_search_is_still_to_come_is_left_alone_unless_the_lock_is_anothers() {
        for (boolean alive : new boolean[]{false, true}) {
            // On a fresh compass, on a pad lock, and on a level up.
            assertEquals(Tap.LEAVE_ALONE, CompassLogic.tap(RESONANCE, NO_LOCK, false, false));
            assertEquals(Tap.LEAVE_ALONE, CompassLogic.tap(1, under(NONE), false, alive));
            assertEquals(Tap.LEAVE_ALONE, CompassLogic.tap(2, under(1), false, alive));

            assertEquals(Tap.RETUNE, CompassLogic.tap(1, under(NONE), true, alive));
            assertEquals(Tap.RETUNE, CompassLogic.tap(2, under(1), true, alive));
        }
    }

    // ── the refresh ──────────────────────────────────────────────────────────

    @Test
    void every_pair_of_enchants_gives_its_refresh() {
        for (int now = NONE; now <= RESONANCE; now++) {
            assertEquals(now == NONE ? Refresh.KEEP : Refresh.SEARCH, CompassLogic.refresh(now, NO_LOCK), "now " + now);
            for (int locked = NONE; locked <= RESONANCE; locked++) {
                Refresh expected = now == locked ? Refresh.KEEP : now == NONE ? Refresh.GO_BLANK : Refresh.SEARCH;
                assertEquals(expected, CompassLogic.refresh(now, under(locked)), "now " + now + ", locked " + locked);
            }
        }
    }

    @Test
    void every_lock_is_followed_but_one_made_under_intuition() {
        assertTrue(CompassLogic.isFollowed(NONE));
        assertTrue(CompassLogic.isFollowed(RESONANCE));
        for (int level = 1; level <= 3; level++) {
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
    void the_ring_is_the_borders_radius_then_half_of_it_then_a_quarter() {
        assertEquals(8, CompassLogic.ringRadius(1, 8));
        assertEquals(4, CompassLogic.ringRadius(2, 8));
        assertEquals(2, CompassLogic.ringRadius(3, 8));
        assertEquals(62, CompassLogic.ringRadius(1, 62));
        assertEquals(31, CompassLogic.ringRadius(2, 62));
        assertEquals(15, CompassLogic.ringRadius(3, 62));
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
                for (int level = 1; level <= 3; level++) {
                    BlockPos point = CompassLogic.ringPoint(random, pad, level, center, radius);
                    String where = "radius " + radius + ", level " + level + ", pad " + pad + ", point " + point;
                    assertTrue(distance(point, center) <= radius, where);
                    int ring = CompassLogic.ringRadius(level, radius);
                    assertTrue(distance(point, pad) <= ring, where);
                    // A block short of seven eighths of the way out, since a point is cut toward the pad to a whole block.
                    assertTrue(distance(point, pad) >= ring * 7 / 8 - 1.5, where);
                }
            }
        }
    }

    @Test
    void a_pad_outside_its_border_throws() {
        BlockPos center = new BlockPos(0, 64, 0);
        for (int level = 1; level <= 3; level++) {
            int each = level;
            assertThrows(IllegalStateException.class, () ->
                    CompassLogic.ringPoint(RandomSource.create(1L), new BlockPos(200, 64, 0), each, center, 62));
        }
    }

    private static double distance(BlockPos a, BlockPos b) {
        return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
    }
}
