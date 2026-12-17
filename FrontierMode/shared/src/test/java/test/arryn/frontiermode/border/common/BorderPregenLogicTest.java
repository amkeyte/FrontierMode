package test.arryn.frontiermode.border.common;

import com.arryn.frontiermode.border.common.BorderPregenLogic;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Border Pregeneration, Which chunks, and in what order: the list {@code BorderPregenLogic} hands the Land Builder.
 * Mirrors {@code BorderMathLogicTest}'s plain-JUnit style.
 */
class BorderPregenLogicTest {

    private static Set<String> keys(List<int[]> chunks) {
        Set<String> keys = new HashSet<>();
        for (int[] c : chunks) {
            keys.add(c[0] + "," + c[1]);
        }
        return keys;
    }

    /** Wherever the center sits in its chunk, the list is every chunk that holds a block whose middle is inside. */
    @Test
    void holds_every_chunk_with_a_block_inside_and_no_other_at_all_256_places_the_center_can_sit() {
        int radius = 40;
        for (int x = -16; x < 0; x++) {
            for (int z = 0; z < 16; z++) {
                Set<String> expected = new HashSet<>();
                for (int dx = -radius; dx <= radius; dx++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        if (dx * dx + dz * dz <= radius * radius) {
                            expected.add(((x + dx) >> 4) + "," + ((z + dz) >> 4));
                        }
                    }
                }
                assertEquals(expected, keys(BorderPregenLogic.chunksFor(x, z, radius)), "center " + x + ", " + z);
            }
        }
    }

    @Test
    void a_radius_of_zero_is_the_center_chunk_alone() {
        List<int[]> chunks = BorderPregenLogic.chunksFor(5, -3, 0);
        assertEquals(1, chunks.size());
        assertEquals(0, chunks.get(0)[0]);
        assertEquals(-1, chunks.get(0)[1]);
    }

    @Test
    void a_center_on_a_chunks_edge_reaches_the_neighbor_it_touches() {
        // Block 0's middle is 0.5, so block -1's middle, in the chunk beside, is exactly 1 away: the closed disk holds it.
        Set<String> keys = keys(BorderPregenLogic.chunksFor(0, 0, 1));
        assertTrue(keys.contains("-1,0"));
        assertTrue(keys.contains("0,-1"));
        assertTrue(keys.contains("0,0"));
    }

    @Test
    void no_chunk_is_listed_twice() {
        List<int[]> chunks = BorderPregenLogic.chunksFor(20000, 20000, 912);
        assertEquals(chunks.size(), keys(chunks).size());
    }

    @Test
    void the_middle_group_comes_first() {
        // 20000 >> 4 is chunk 1250. The middle group is the 4 by 4 chunks 1248 to 1251, and all 16 are inside this disk.
        List<int[]> chunks = BorderPregenLogic.chunksFor(20000, 20000, 912);
        for (int i = 0; i < 16; i++) {
            int[] c = chunks.get(i);
            assertTrue(c[0] >= 1248 && c[0] <= 1251 && c[1] >= 1248 && c[1] <= 1251, "chunk " + i + " is " + c[0] + "," + c[1]);
        }
    }

    @Test
    void neighbors_are_kept_together() {
        List<int[]> chunks = BorderPregenLogic.chunksFor(20000, 20000, 912);

        double steps = 0;
        for (int i = 1; i < chunks.size(); i++) {
            int[] a = chunks.get(i - 1);
            int[] b = chunks.get(i);
            steps += Math.max(Math.abs(a[0] - b[0]), Math.abs(a[1] - b[1]));
        }
        assertTrue(steps / chunks.size() < 2, "average step " + steps / chunks.size());
    }

    @Test
    void the_list_is_the_same_every_time() {
        List<int[]> first = BorderPregenLogic.chunksFor(-37, 91, 150);
        List<int[]> second = BorderPregenLogic.chunksFor(-37, 91, 150);

        assertEquals(first.size(), second.size());
        for (int i = 0; i < first.size(); i++) {
            assertEquals(first.get(i)[0], second.get(i)[0]);
            assertEquals(first.get(i)[1], second.get(i)[1]);
        }
    }

    @Test
    void a_negative_radius_is_rejected() {
        assertThrows(IllegalArgumentException.class, () -> BorderPregenLogic.chunksFor(0, 0, -1));
    }
}
