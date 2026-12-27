package test.arryn.frontiermode.boss.common.fixture;

import com.arryn.frontiermode.boss.common.fixture.BossRecord;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a record remembers of its body, and which bodies are not its own. */
// see wiki frontiermode/architecture/boss/held-bodies § What the record remembers
class BossRecordTest {

    private static final UUID BODY = UUID.randomUUID();
    private static final BlockPos HOME = new BlockPos(100, 70, -40);
    private static final ChunkPos CHUNK = new ChunkPos(6, -3);

    private static BossRecord unmaterialized() {
        return new BossRecord(UUID.randomUUID(), "keeper", HOME, null, null, true, 1.0F);
    }

    @Test
    void materialized_sets_the_body_and_its_chunk() {
        BossRecord record = unmaterialized().materializedAt(BODY, CHUNK, 2.5F);
        assertEquals(BODY, record.bossEntityId());
        assertEquals(CHUNK, record.bodyChunk());
        assertEquals(2.5F, record.scale());
        assertTrue(record.materialized());
    }

    @Test
    void moved_changes_the_chunk_alone() {
        BossRecord before = unmaterialized().materializedAt(BODY, CHUNK, 2.5F);
        BossRecord after = before.movedTo(new ChunkPos(7, -3));
        assertEquals(new ChunkPos(7, -3), after.bodyChunk());
        assertEquals(before.bossId(), after.bossId());
        assertEquals(before.kind(), after.kind());
        assertEquals(HOME, after.position());
        assertEquals(BODY, after.bossEntityId());
        assertEquals(2.5F, after.scale());
        assertTrue(after.alive());
    }

    @Test
    void dematerialized_clears_the_body_and_its_chunk_and_keeps_the_rest() {
        BossRecord record = unmaterialized().materializedAt(BODY, CHUNK, 2.5F).dematerialized();
        assertNull(record.bossEntityId());
        assertNull(record.bodyChunk());
        assertEquals(HOME, record.position());
        assertEquals(2.5F, record.scale());
        assertTrue(record.alive());
    }

    @Test
    void defeated_keeps_naming_the_dead_body() {
        BossRecord record = unmaterialized().materializedAt(BODY, CHUNK, 1.0F).defeated();
        assertEquals(BODY, record.bossEntityId());
        assertEquals(CHUNK, record.bodyChunk());
        assertFalse(record.alive());
    }

    @Test
    void a_body_is_extra_without_a_record_and_when_the_record_names_another_or_none() {
        assertTrue(BossRecord.isExtra(Optional.empty(), BODY));
        assertTrue(BossRecord.isExtra(Optional.of(unmaterialized()), BODY));
        assertTrue(BossRecord.isExtra(
                Optional.of(unmaterialized().materializedAt(UUID.randomUUID(), CHUNK, 1.0F)), BODY));
    }

    @Test
    void the_body_its_record_names_is_its_own_defeated_or_not() {
        BossRecord record = unmaterialized().materializedAt(BODY, CHUNK, 1.0F);
        assertFalse(BossRecord.isExtra(Optional.of(record), BODY));
        assertFalse(BossRecord.isExtra(Optional.of(record.defeated()), BODY));
    }
}
