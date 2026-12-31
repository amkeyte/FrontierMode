package com.arryn.frontiermode.border.common;

import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.border.common.fixture.Border;
import com.arryn.satchel.common.tunable.Tunable;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.OptionalInt;

/**
 * Border's balance numbers, and how the next Border on the path is chosen. It proposes values only: it creates and
 * changes no Border and touches no fixture, and {@code BordersCrudFacet} may still reject what it proposes.
 *
 * <p>The first Border is centered on the level's spawn position, and a radius is a function of path position alone,
 * growing in waves: see {@link BorderRules#radiusForPathPosition}.
 *
 * <p>A Tunable is constructed at each read.
 */
public final class BorderRules {

    public static final List<String> DEFAULT_BORDER_NAMES = List.of(
            "Ashring",
            "Dawnmark",
            "Ironveil",
            "Stormreach",
            "Emberline",
            "Frostward",
            "Goldfall",
            "Nightwatch",
            "Starbound",
            "Thornwall",
            "Grimline",
            "Skyreach",
            "Redmarch",
            "Shadowmere",
            "Brightward",
            "Deepwatch",
            "Highfall",
            "Runehold",
            "Mistbound",
            "Blackgate"
    );
    // The random direction chooseNextCenter picks.
    private static final RandomSource RNG = RandomSource.create();

    private BorderRules() {
    }

    /**
     * Choose the center position for the very first border in a level.
     */
    public static BlockPos chooseInitialCenter(Level level) {
        // Use the shared spawn position as a sensible default.
        return level.getSharedSpawnPos();
    }

    /**
     * The center of the next Border on the path when the caller has none to give: 30 blocks from
     * {@code previous}'s, in a random direction.
     */
    public static BlockPos chooseNextCenter(Level level, Border previous) {
        // A random horizontal direction.
        double angle = RNG.nextDouble() * Math.PI * 2.0;

        int dx = (int) Math.round(Math.cos(angle) * 30);
        int dz = (int) Math.round(Math.sin(angle) * 30);

        BlockPos c = previous.center();
        return new BlockPos(
                c.getX() + dx,
                c.getY(),
                c.getZ() + dz
        );
    }

    /**
     * The radius of the Border at 1-based position {@code pathPosition} on the path (the first Border
     * is 1). A function of path position alone, never of layer or of a previous Border's radius.
     *
     * <p>Growth in waves. {@code radius(p) = round(base x factor(0) x ... x factor(p-1))}, computed
     * from the base every time so rounding never accumulates and an edit to one Border's radius never
     * shifts the ones after it.
     *
     * <p>Each wave is a half-cosine sweep of {@code borderWaveLength} steps, from
     * {@code 1 + borderWaveAmplitude} down to exactly 1.0 (a flat step, which still recenters), then
     * the next wave opens wide again. Defaults (5, 0.5, 5) give factors 1.5, 1.43, 1.25, 1.07, 1.0 and
     * radii 8, 11, 13, 14, 14, 22, 31, 38, 41, 41, 62 for positions 1-11. A row already in a config
     * CSV wins over a Tunable's default.
     */
    // see wiki frontiermode/architecture/border/changes § Radius: growth in waves
    public static int radiusForPathPosition(Level level, int pathPosition) {
        int base = new Tunable("borderBaseRadius", 1, 1000, 5).intValue();
        float amplitude = new Tunable("borderWaveAmplitude", 0f, 2f, 0.5f).floatValue();
        int waveLength = borderWaveLength();

        long radius = BorderMath.waveRadius(base, amplitude, waveLength, pathPosition);
        return (int) Math.max(BorderConstants.MIN_RADIUS, Math.min(radius, Integer.MAX_VALUE));
    }

    // ------------------------------------------------------------------
    // Sound gains (effects.md § Sound gain): each multiplies the volume its sound is played at.
    // ------------------------------------------------------------------

    /** Gain of the Entry Cue's placed sound, {@code entry_cue}. */
    public static float entryCueGain() {
        return new Tunable("entryCueGain", 0f, 4f, 2.34f).floatValue();
    }

    /** Gain of the Entry Cue's head sound, {@code entry_cue_head}. */
    public static float entryCueHeadGain() {
        return new Tunable("entryCueHeadGain", 0f, 4f, 2.0f).floatValue();
    }

    // The master over the Wilds' ambient sounds: the unease and every low loop, on top of each one's own gain.
    private static float wildsAmbientGain() {
        return new Tunable("wildsAmbientGain", 0f, 4f, 0.71f).floatValue();
    }

    /** Gain of the Wilds' ambient unease, with the Wilds' master gain in it. */
    public static float uneaseGain() {
        return wildsAmbientGain() * new Tunable("uneaseGain", 0f, 4f, 2.0f).floatValue();
    }

    /** Gain of the low loop's file for {@code kind}, with the Wilds' master gain in it. */
    public static float loopGain(WildsLoopKind kind) {
        return wildsAmbientGain() * switch (kind) {
            case SCOURGE -> new Tunable("loopScourgeGain", 0f, 4f, 0.65f).floatValue();
            case FOREST -> new Tunable("loopForestGain", 0f, 4f, 0.25f).floatValue();
            case SWAMP -> new Tunable("loopSwampGain", 0f, 4f, 1.54f).floatValue();
            case DESERT -> new Tunable("loopDesertGain", 0f, 4f, 1.0f).floatValue();
            case SNOW -> new Tunable("loopSnowGain", 0f, 4f, 1.0f).floatValue();
            case CAVES -> new Tunable("loopCavesGain", 0f, 4f, 0.61f).floatValue();
            case OCEAN -> new Tunable("loopOceanGain", 0f, 4f, 0.74f).floatValue();
            case UNDERWATER -> new Tunable("loopUnderwaterGain", 0f, 4f, 1.0f).floatValue();
            case OTHER -> new Tunable("loopOtherGain", 0f, 4f, 0.64f).floatValue();
        };
    }

    /** Border's growth-wave length. */
    // see wiki frontiermode/architecture/border/changes § Radius: growth in waves
    public static int borderWaveLength() {
        return new Tunable("borderWaveLength", 2, 20, 5).intValue();
    }

    /**
     * A path position's step within its growth wave, 1 to {@link BorderRules#borderWaveLength()}; the last step
     * is the wave's flat Border. The Keeper's milestone test reads it through {@code BorderAPI.waveStep}.
     */
    // see wiki frontiermode/architecture/border/changes § Radius: growth in waves
    public static int waveStep(int pathPosition) {
        return BorderMathLogic.waveStep(pathPosition, borderWaveLength());
    }

    /**
     * The Relevant Border among {@code containing}, the Borders that hold {@code pos}: the lowest layer wins, and the
     * nearest center breaks a tie. Null when {@code containing} is empty.
     */
    // see wiki frontiermode/architecture/border-vocabulary § Relevance
    public static Border getRelevant(List<Border> containing, BlockPos pos) {

        if (containing.isEmpty()) {
            return null;
        }

        Border best = null;
        int bestLayer = Integer.MAX_VALUE;
        double bestCenterDistSq = Double.MAX_VALUE;

        for (Border border : containing) {
            int layer = border.layer();
            double centerDistSq = BorderAPI.MATH.distanceSqToCenter(border, pos);

            if (best == null
                    || layer < bestLayer
                    || (layer == bestLayer && centerDistSq < bestCenterDistSq)) {

                best = border;
                bestLayer = layer;
                bestCenterDistSq = centerDistSq;
            }
        }

        return best;
    }

    @SuppressWarnings("SameReturnValue")
    public static List<String> borderNames() {
        return DEFAULT_BORDER_NAMES;
    }


    // ------------------------------------------------------------------ Difficulty: a layer is one
    // input to it and not its definition (border-vocabulary.md § Difficulty).
    // ------------------------------------------------------------------

    /**
     * A Border's layer as a difficulty rating: the one formula, for ambient and boss difficulty both. The rating equals
     * the layer today, and the two words stay distinct.
     */
    public static int layerToDifficulty(int layer) {
        return layer;
    }

    /**
     * The ambient difficulty at a point: the Relevant Border's layer ({@link BorderRules#getRelevant}) through
     * {@link BorderRules#layerToDifficulty}. Empty when no Border holds the point. It takes the Borders and not a
     * layer, so that no caller skips the Relevance step.
     */
    public static OptionalInt ambientDifficultyAt(List<Border> containing, BlockPos pos) {
        Border relevant = getRelevant(containing, pos);
        if (relevant == null) {
            return OptionalInt.empty();
        }
        return OptionalInt.of(layerToDifficulty(relevant.layer()));
    }
}
