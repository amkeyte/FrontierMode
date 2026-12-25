package test.arryn.frontiermode.bosstell.common.fixture;

import com.arryn.frontiermode.bosstell.common.fixture.LastGatewayFixture;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** special-compass.md § Enchanted in the End: what is remembered for each player and what is saved, with no level. */
class LastGatewayFixtureTest {

    private static final UUID ONE = new UUID(1L, 1L);
    private static final UUID OTHER = new UUID(2L, 2L);
    private static final BlockPos NORTH = new BlockPos(-674, 75, -865);
    private static final BlockPos SOUTH = new BlockPos(1251, 68, 143);

    @Test
    void what_it_saves_for_two_players_it_loads_again() {
        LastGatewayFixture saved = new LastGatewayFixture();
        saved.remember(ONE, NORTH);
        saved.remember(OTHER, SOUTH);

        LastGatewayFixture loaded = new LastGatewayFixture();
        loaded.hydrateFromNBT(saved.saveToNBT());
        assertEquals(Optional.of(NORTH), loaded.of(ONE));
        assertEquals(Optional.of(SOUTH), loaded.of(OTHER));
    }

    @Test
    void a_world_with_nothing_saved_remembers_nobody() {
        LastGatewayFixture loaded = new LastGatewayFixture();
        loaded.hydrateFromNBT(new CompoundTag());
        assertEquals(Optional.empty(), loaded.of(ONE));
    }

    // markDirty() is what moves the revision.
    @Test
    void the_gateway_it_already_holds_does_not_mark_it_dirty_and_another_one_does() {
        LastGatewayFixture fixture = new LastGatewayFixture();
        long before = fixture.revision();
        fixture.remember(ONE, NORTH);
        long first = fixture.revision();
        assertTrue(first > before);

        fixture.remember(ONE, new BlockPos(NORTH.getX(), NORTH.getY(), NORTH.getZ()));
        assertEquals(first, fixture.revision());

        fixture.remember(ONE, SOUTH);
        long second = fixture.revision();
        assertTrue(second > first);
        assertEquals(Optional.of(SOUTH), fixture.of(ONE));

        // The same gateway, but new to this player.
        fixture.remember(OTHER, SOUTH);
        assertTrue(fixture.revision() > second);
    }
}
