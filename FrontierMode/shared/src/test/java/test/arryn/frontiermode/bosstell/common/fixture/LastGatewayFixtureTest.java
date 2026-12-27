package test.arryn.frontiermode.bosstell.common.fixture;

import com.arryn.frontiermode.bosstell.common.fixture.LastGatewayFixture;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What is remembered for each player and what is saved, with no level. */
// see wiki frontiermode/architecture/special-compass § Enchanted in the End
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
        CompoundTag tag = new CompoundTag();
        call(saved, "saveGateways", tag);
        call(loaded, "loadGateways", tag);
        assertEquals(Optional.of(NORTH), loaded.of(ONE));
        assertEquals(Optional.of(SOUTH), loaded.of(OTHER));
    }

    @Test
    void a_world_with_nothing_saved_remembers_nobody() {
        LastGatewayFixture loaded = new LastGatewayFixture();
        call(loaded, "loadGateways", new CompoundTag());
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

    // One of the two methods the fixture registers with Satchel. Satchel's own saveToNBT() can't run in a test on
    // forge-1.20.1: a Gradle build leaves Satchel's jar with the names an install has for Minecraft's methods, and the
    // tests run on the readable ones.
    private static void call(LastGatewayFixture fixture, String method, CompoundTag tag) {
        try {
            Method found = LastGatewayFixture.class.getDeclaredMethod(method, CompoundTag.class);
            found.setAccessible(true);
            found.invoke(fixture, tag);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(method, e);
        }
    }
}
