package test.arryn.satchel.land;

import com.arryn.satchel.common.land.LandNotes;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LandNotesTest {

    private final LandNotes notes = new LandNotes();

    @Test
    void a_chunk_is_there_once_it_is_noted() {
        assertFalse(notes.has(ChunkPos.asLong(3, 4)));
        notes.add(ChunkPos.asLong(3, 4));
        assertTrue(notes.has(ChunkPos.asLong(3, 4)));
        assertFalse(notes.has(ChunkPos.asLong(4, 3)));
    }

    @Test
    void every_chunk_around_the_corner_of_four_pages_has_its_own_note() {
        Set<Long> noted = new HashSet<>();
        Random random = new Random(1);
        for (int x = -40; x < 40; x++) {
            for (int z = -40; z < 40; z++) {
                if (random.nextBoolean()) noted.add(ChunkPos.asLong(x, z));
            }
        }
        noted.forEach(notes::add);
        for (int x = -40; x < 40; x++) {
            for (int z = -40; z < 40; z++) {
                assertEquals(noted.contains(ChunkPos.asLong(x, z)), notes.has(ChunkPos.asLong(x, z)), x + ", " + z);
            }
        }
    }

    @Test
    void the_far_corners_of_a_world_are_apart() {
        notes.add(ChunkPos.asLong(1_875_000, -1_875_000));
        assertTrue(notes.has(ChunkPos.asLong(1_875_000, -1_875_000)));
        assertFalse(notes.has(ChunkPos.asLong(-1_875_000, 1_875_000)));
        assertFalse(notes.has(ChunkPos.asLong(1_875_000, 1_875_000)));
    }
}
