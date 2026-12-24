package test.arryn.frontiermode.bosstell.server;

import com.arryn.frontiermode.bosstell.server.EndGateways;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** special-compass.md § Finding the gateway: the End's own dice, and the search outward over them, with no level. */
class EndGatewaysTest {

    // The world seed of a saved End, in which the chunk below has a gateway and no other in the area does.
    private static final long SAVED_END = 1508281592L;

    @Test
    void the_dice_give_the_gateway_that_is_there_and_no_other() {
        Map<ChunkPos, BlockPos> found = new HashMap<>();
        for (int x = -60; x <= -25; x++) {
            for (int z = -70; z <= -40; z++) {
                ChunkPos chunk = new ChunkPos(x, z);
                EndGateways.roll(SAVED_END, chunk, 0).ifPresent(gateway -> found.put(chunk, gateway));
            }
        }
        assertEquals(Map.of(new ChunkPos(-43, -55), new BlockPos(-674, 0, -865)), found);
    }

    @Test
    void the_search_outward_finds_the_nearest_from_anywhere_in_a_chunk() {
        RandomSource random = RandomSource.create(9L);
        for (int trial = 0; trial < 300; trial++) {
            Map<ChunkPos, BlockPos> gateways = new HashMap<>();
            for (int i = 0; i < 6; i++) {
                BlockPos at = new BlockPos(random.nextInt(640) - 320, 0, random.nextInt(640) - 320);
                gateways.put(new ChunkPos(at), at);
            }
            BlockPos from = new BlockPos(random.nextInt(320) - 160, 64, random.nextInt(320) - 160);
            long nearest = gateways.values().stream().mapToLong(at -> distanceSq(at, from)).min().orElseThrow();

            BlockPos answer = EndGateways.nearestInRings(from, 200, chunk -> Optional.ofNullable(gateways.get(chunk)))
                    .orElseThrow();
            assertEquals(nearest, distanceSq(answer, from), "from " + from + " among " + gateways.values());
        }
    }

    @Test
    void the_search_asks_every_chunk_once_and_stops_after_its_rings() {
        List<ChunkPos> asked = new ArrayList<>();
        assertEquals(Optional.empty(), EndGateways.nearestInRings(new BlockPos(-5, 64, 40), 3, chunk -> {
            asked.add(chunk);
            return Optional.empty();
        }));
        assertEquals(49, asked.size());
        assertEquals(49, asked.stream().distinct().count());
        assertEquals(new ChunkPos(-4, -1), asked.stream()
                .min(Comparator.comparingInt((ChunkPos chunk) -> chunk.x).thenComparingInt(chunk -> chunk.z)).orElseThrow());
    }

    private static long distanceSq(BlockPos a, BlockPos b) {
        long dx = a.getX() - b.getX();
        long dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }
}
