package test.arryn.frontiermode.boss.server.commands;

import com.arryn.frontiermode.boss.common.fixture.BossRecord;
import com.arryn.frontiermode.boss.server.commands.BossSelector;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** {@code @nearest} is the nearest living boss with a position, whether or not its body has appeared yet. */
// see wiki frontiermode/architecture/boss-commands § Selector scheme
class BossSelectorTest {

    private static BossRecord record(BlockPos position, boolean appeared, boolean alive) {
        return new BossRecord(UUID.randomUUID(), "keeper", position, appeared ? UUID.randomUUID() : null,
                appeared ? new ChunkPos(position) : null, alive, 1.0F);
    }

    @Test
    void a_living_boss_that_has_not_appeared_is_chosen() {
        BossRecord unseen = record(new BlockPos(900, 70, 0), false, true);

        assertEquals(List.of(unseen), BossSelector.nearestTo(List.of(unseen), 0, 70, 0));
    }

    @Test
    void the_nearest_wins_whether_or_not_either_has_appeared() {
        BossRecord nearUnseen = record(new BlockPos(100, 70, 0), false, true);
        BossRecord farAppeared = record(new BlockPos(400, 70, 0), true, true);

        assertEquals(List.of(nearUnseen), BossSelector.nearestTo(List.of(farAppeared, nearUnseen), 0, 70, 0));
        assertEquals(List.of(farAppeared), BossSelector.nearestTo(List.of(farAppeared, nearUnseen), 500, 70, 0));
    }

    @Test
    void a_defeated_boss_is_never_chosen_even_when_it_is_nearest() {
        BossRecord defeated = record(new BlockPos(10, 70, 0), true, false);
        BossRecord tip = record(new BlockPos(800, 70, 0), false, true);

        assertEquals(List.of(tip), BossSelector.nearestTo(List.of(defeated, tip), 0, 70, 0));
        assertTrue(BossSelector.nearestTo(List.of(defeated), 0, 70, 0).isEmpty());
    }

    @Test
    void a_boss_with_no_position_yet_is_not_chosen() {
        BossRecord unpositioned = record(null, false, true);
        BossRecord positioned = record(new BlockPos(300, 70, 0), false, true);

        assertEquals(List.of(positioned), BossSelector.nearestTo(List.of(unpositioned, positioned), 0, 70, 0));
        assertTrue(BossSelector.nearestTo(List.of(unpositioned), 0, 70, 0).isEmpty());
    }

    @Test
    void no_bosses_gives_no_match() {
        assertTrue(BossSelector.nearestTo(List.of(), 0, 70, 0).isEmpty());
    }
}
