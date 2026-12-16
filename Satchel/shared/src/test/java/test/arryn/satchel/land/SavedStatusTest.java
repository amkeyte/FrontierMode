package test.arryn.satchel.land;

import com.arryn.satchel.server.land.SavedStatus;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SavedStatusTest {

    private static boolean isFull(CompoundTag chunk) {
        SavedStatus status = new SavedStatus();
        chunk.acceptAsRoot(status);
        return status.isFull();
    }

    private static CompoundTag chunk(String status) {
        CompoundTag nested = new CompoundTag();
        nested.putString("Status", "minecraft:full");
        CompoundTag chunk = new CompoundTag();
        chunk.putInt("xPos", 3);
        chunk.put("structures", nested);
        chunk.putString("Other", "minecraft:full");
        if (status != null) chunk.putString("Status", status);
        return chunk;
    }

    @Test
    void full_is_full() {
        assertTrue(isFull(chunk("minecraft:full")));
    }

    @Test
    void anything_short_of_full_is_not() {
        assertFalse(isFull(chunk("minecraft:features")));
    }

    @Test
    void only_the_chunks_own_status_counts() {
        assertFalse(isFull(chunk(null)));
    }

    @Test
    void a_chunk_that_is_not_saved_is_not_full() {
        assertFalse(new SavedStatus().isFull());
    }
}
