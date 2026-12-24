package com.arryn.frontiermode.bosstell.server;

import com.arryn.frontiermode.bosstell.common.CompassLogic;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.QuartPos;
import net.minecraft.data.worldgen.placement.EndPlacements;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Function;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The gateways that lead from the End's outer islands back to its main one (special-compass.md § Finding the gateway).
 * There are two kinds: the ones the End generates, which the game places by dice on the world seed, so that the same dice
 * tell where they are without building any land, and the ones players' own trips out have made, which are known only
 * where the land is loaded.
 */
public final class EndGateways {

    private static final int STEP = GenerationStep.Decoration.SURFACE_STRUCTURES.ordinal();

    // One chunk in 700 rolls a gateway, as EndPlacements places them.
    private static final float CHANCE = 1.0F / 700.0F;

    // How many chunks out the dice are rolled. From the highlands the nearest one is rarely a hundred away.
    private static final int MAX_RINGS = 200;

    // The End's biomes are the same at every height.
    private static final int BIOME_Y = 64;

    private EndGateways() {
    }

    /**
     * The gateway back that is nearest to {@code from} along the ground, or empty if none was found. Its height is not
     * known for one the End generates in land nobody has built. Server only.
     */
    public static Optional<BlockPos> nearest(Level end, BlockPos from) {
        ServerLevel server = (ServerLevel) end;
        return Stream.concat(nearestGenerated(server, from).stream(), inLoadedLand(server, from))
                .min(Comparator.comparingLong(gateway -> distanceSq(gateway, from)));
    }

    private static Optional<BlockPos> nearestGenerated(ServerLevel end, BlockPos from) {
        ChunkGenerator generator = end.getChunkSource().getGenerator();
        List<Holder<Biome>> biomes = List.copyOf(generator.getBiomeSource().possibleBiomes());
        Function<Holder<Biome>, List<HolderSet<PlacedFeature>>> featuresOf =
                biome -> generator.getBiomeGenerationSettings(biome).features();

        // A datapack's End may have no gateways of its own.
        Optional<PlacedFeature> feature = biomes.stream()
                .flatMap(biome -> featuresOf.apply(biome).stream())
                .flatMap(HolderSet::stream)
                .filter(placed -> placed.is(EndPlacements.END_GATEWAY_RETURN))
                .map(Holder::value)
                .findFirst();
        if (feature.isEmpty()) {
            return Optional.empty();
        }
        // The dice depend on the feature's place among its step's features. The generator sorts them this way too, and
        // keeps what it found to itself.
        List<FeatureSorter.StepFeatureData> steps = FeatureSorter.buildFeaturesPerStep(biomes, featuresOf, true);
        List<PlacedFeature> ofStep = steps.size() > STEP ? steps.get(STEP).features() : List.of();
        OptionalInt index = IntStream.range(0, ofStep.size()).filter(i -> ofStep.get(i) == feature.get()).findFirst();
        if (index.isEmpty()) {
            return Optional.empty();
        }
        return nearestInRings(from, MAX_RINGS, chunk -> roll(end.getSeed(), chunk, index.getAsInt())
                .filter(gateway -> generator.getBiomeGenerationSettings(biomeAt(end, gateway)).hasFeature(feature.get())));
    }

    /**
     * What the End's dice give for {@code chunk}: where its gateway stands, at height 0, or empty if it has none. The biome
     * there still has to be one with gateways.
     *
     * @param featureIndex the place of the gateways' feature among the features of its step
     */
    public static Optional<BlockPos> roll(long worldSeed, ChunkPos chunk, int featureIndex) {
        WorldgenRandom random = new WorldgenRandom(new XoroshiroRandomSource(worldSeed));
        long decorationSeed = random.setDecorationSeed(worldSeed, chunk.getMinBlockX(), chunk.getMinBlockZ());
        random.setFeatureSeed(decorationSeed, featureIndex, STEP);
        if (random.nextFloat() >= CHANCE) {
            return Optional.empty();
        }
        int x = chunk.getMinBlockX() + random.nextInt(16);
        int z = chunk.getMinBlockZ() + random.nextInt(16);
        return Optional.of(new BlockPos(x, 0, z));
    }

    /**
     * The nearest of the places {@code inChunk} answers, asked of the chunks in square rings outward from {@code from}: it
     * stops when no chunk left could hold a nearer one, or after {@code rings} rings.
     */
    public static Optional<BlockPos> nearestInRings(BlockPos from, int rings,
                                                    Function<ChunkPos, Optional<BlockPos>> inChunk) {
        ChunkPos middle = new ChunkPos(from);
        BlockPos nearest = null;
        for (int ring = 0; ring <= rings; ring++) {
            // From anywhere in the middle chunk, no block of this ring is nearer than this.
            long closest = Math.max(0L, 16L * ring - 15L);
            if (nearest != null && closest * closest >= distanceSq(nearest, from)) {
                break;
            }
            for (int dx = -ring; dx <= ring; dx++) {
                // The two sides of the ring are whole columns of chunks, and between them only the ends count.
                int step = ring == 0 || Math.abs(dx) == ring ? 1 : 2 * ring;
                for (int dz = -ring; dz <= ring; dz += step) {
                    Optional<BlockPos> found = inChunk.apply(new ChunkPos(middle.x + dx, middle.z + dz));
                    if (found.isPresent()
                            && (nearest == null || distanceSq(found.get(), from) < distanceSq(nearest, from))) {
                        nearest = found.get();
                    }
                }
            }
        }
        return Optional.ofNullable(nearest);
    }

    private static Stream<BlockPos> inLoadedLand(ServerLevel end, BlockPos from) {
        int viewDistance = end.getServer().getPlayerList().getViewDistance();
        return ChunkPos.rangeClosed(new ChunkPos(from), viewDistance)
                .map(chunk -> end.getChunkSource().getChunkNow(chunk.x, chunk.z))
                .filter(Objects::nonNull)
                .flatMap(chunk -> chunk.getBlockEntities().entrySet().stream())
                .filter(entry -> entry.getValue().getType() == BlockEntityType.END_GATEWAY)
                .map(Map.Entry::getKey)
                .filter(gateway -> !CompassLogic.isOnMainIsland(gateway));
    }

    // Asked of the biome source, which builds and loads nothing.
    private static Holder<Biome> biomeAt(ServerLevel end, BlockPos pos) {
        return end.getUncachedNoiseBiome(QuartPos.fromBlock(pos.getX()), QuartPos.fromBlock(BIOME_Y),
                QuartPos.fromBlock(pos.getZ()));
    }

    private static long distanceSq(BlockPos a, BlockPos b) {
        long dx = a.getX() - b.getX();
        long dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }
}
