package com.arryn.frontiermode.keeper.server;

import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.border.common.fixture.Border;
import com.arryn.frontiermode.boss.BossAPI;
import com.arryn.frontiermode.boss.common.fixture.BossFixture;
import com.arryn.frontiermode.boss.common.fixture.BossRecord;
import com.arryn.frontiermode.keeper.KeeperAPI;
import com.arryn.frontiermode.keeper.KeeperRegisters;
import com.arryn.frontiermode.keeper.blocks.GrowthBlock;
import com.arryn.frontiermode.keeper.blocks.GrowthVineBlock;
import com.arryn.frontiermode.keeper.common.fixture.KeeperFixture;
import com.arryn.frontiermode.keeper.common.fixture.PadRecord;
import com.arryn.frontiermode.siting.SitingAPI;
import com.arryn.satchel.common.platform.PlatformBound;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The purple vines, mushrooms and crystals around a milestone Keeper's pad: puts them there when the pad is built,
 * shatters them when the Keeper falls, and tells a piece whether it should still be there. What stands in the world is
 * the only record of them.
 */
// see wiki frontiermode/architecture/keeper/growth
@PlatformBound(reason = "block placement")
public final class AmethystGrowth {

    /** How far from the pad's center a piece may stand, on every axis. */
    public static final int REACH = 10;

    // The vines: strands that run down a trunk, each of a length between the two, and patches of one block.
    private static final int STRANDS = 5;
    private static final int STRAND_MIN = 2;
    private static final int STRAND_MAX = 4;
    private static final int PATCHES = 3;

    private static final int MUSHROOMS = 12;
    private static final int CRYSTALS = 4;

    // The last piece is gone this many ticks after the burst, before the chime's first ping.
    private static final int SHATTER_TICKS = 12;

    private AmethystGrowth() {
    }

    /** A place a piece could go, in air, and the direction it would point there. */
    public record Place(BlockPos pos, Direction facing) {
    }

    /**
     * Grows the pieces around {@code pad}, which has just been built, inside {@code border}. Each kind takes its number of
     * the places there are at random, and where there are too few it takes what there is. The land has to be loaded one
     * block past {@link #REACH}, since placing a piece makes the game look at the blocks beside it.
     */
    public static void place(Level level, PadRecord pad, Border border) {
        List<Place> onTrunks = new ArrayList<>();
        List<Place> onGround = new ArrayList<>();
        for (BlockPos pos : around(pad.center())) {
            if (level.getBlockState(pos).is(BlockTags.LOGS)) {
                for (Direction facing : Direction.Plane.HORIZONTAL) {
                    addIfOpen(level, pad, border, pos.relative(facing), facing, onTrunks);
                }
            }
            if (pos.getY() == pad.center().getY()) {
                BlockPos ground = SitingAPI.groundAt(level, pos);
                if (isNatural(level, ground.below())) {
                    addIfOpen(level, pad, border, ground, Direction.UP, onGround);
                }
            }
        }

        Set<BlockPos> taken = new HashSet<>();
        BlockState vine = KeeperRegisters.GROWTH_VINE.get().defaultBlockState();
        int strands = growStrands(level, onTrunks, vine, taken);
        int patches = grow(level, onTrunks, PATCHES,
                vine.setValue(GrowthVineBlock.PART, GrowthVineBlock.Part.PATCH), taken);
        int mushrooms = grow(level, onGround, MUSHROOMS, KeeperRegisters.GROWTH_MUSHROOM.get().defaultBlockState(), taken);
        int crystals = grow(level, onGround, CRYSTALS, KeeperRegisters.GROWTH_CRYSTAL.get().defaultBlockState(), taken);
        OUT.info("[Keeper] place(): " + strands + " strands and " + patches + " patches of vine, " + mushrooms
                + " mushrooms and " + crystals + " crystals grew around the pad at " + pad.center());
    }

    /**
     * Shatters the pieces around the pad centered at {@code center}, one after another from the nearest outward, starting
     * the tick after this one. Each waits as a block tick of the game's own, saved with its chunk. A piece in a chunk that
     * is not loaded goes quietly later.
     */
    public static void shatter(Level level, BlockPos center) {
        List<BlockPos> pieces = new ArrayList<>();
        for (BlockPos pos : around(center)) {
            if (level.isLoaded(pos) && level.getBlockState(pos).getBlock() instanceof GrowthBlock) {
                pieces.add(pos.immutable());
            }
        }
        pieces.sort(Comparator.comparingDouble(center::distSqr));
        for (int i = 0; i < pieces.size(); i++) {
            BlockPos piece = pieces.get(i);
            level.scheduleTick(piece, level.getBlockState(piece).getBlock(), shatterDelay(i, pieces.size()));
        }
        OUT.debug("[Keeper] shatter(): " + pieces.size() + " pieces of growth break around the pad at " + center);
    }

    /** How many ticks after the burst piece {@code index} of {@code pieces} breaks, counted from 0, nearest first. */
    public static int shatterDelay(int index, int pieces) {
        return 1 + index * SHATTER_TICKS / pieces;
    }

    /**
     * Whether the piece at {@code pos} has no Keeper to stand for: no living milestone Keeper's pad is centered within
     * {@link #REACH} of it. No while the records cannot be read, or every Keeper would seem dead.
     */
    public static boolean isLeftOver(Level level, BlockPos pos) {
        Optional<KeeperFixture> keepers = KeeperAPI.keepers(level);
        Optional<BossFixture> bosses = BossAPI.bosses(level);
        if (keepers.isEmpty() || bosses.isEmpty()) {
            return false;
        }
        return keepers.get().all().stream()
                .filter(keeper -> keeper.platformBuilt() && isWithinReach(keeper.platformPos(), pos))
                .filter(KeeperAPI::isMilestone)
                .noneMatch(keeper -> bosses.get().get(keeper.bossId()).map(BossRecord::alive).orElse(false));
    }

    /** Whether {@code pos} is within {@link #REACH} of {@code center} on every axis. */
    public static boolean isWithinReach(BlockPos center, BlockPos pos) {
        return Math.abs(pos.getX() - center.getX()) <= REACH
                && Math.abs(pos.getY() - center.getY()) <= REACH
                && Math.abs(pos.getZ() - center.getZ()) <= REACH;
    }

    // Every block within REACH of the center. The position is the same object each time, moved.
    private static Iterable<BlockPos> around(BlockPos center) {
        return BlockPos.betweenClosed(center.offset(-REACH, -REACH, -REACH), center.offset(REACH, REACH, REACH));
    }

    // Only in air, so a piece replaces nothing, and off the pad.
    private static void addIfOpen(Level level, PadRecord pad, Border border, BlockPos pos, Direction facing,
                                  List<Place> places) {
        boolean overPad = pos.getX() >= pad.min().getX() && pos.getX() <= pad.max().getX()
                && pos.getZ() >= pad.min().getZ() && pos.getZ() <= pad.max().getZ();
        if (!overPad && isWithinReach(pad.center(), pos) && BorderAPI.MATH.isInside(border, pos)
                && level.getBlockState(pos).isAir()) {
            places.add(new Place(pos, facing));
        }
    }

    private static boolean isNatural(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return (state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD))
                && state.isFaceSturdy(level, pos, Direction.UP);
    }

    /**
     * The blocks of a strand of vine from {@code top} down, {@code length} of them at most. Each has to be one of
     * {@code places} that points the same way, and not {@code taken}, or the strand ends above it: at the foot of the trunk,
     * over something in the way, at the Border's line or at {@link #REACH}. Empty if {@code top} itself is taken.
     */
    public static List<BlockPos> strand(Place top, Set<Place> places, Set<BlockPos> taken, int length) {
        List<BlockPos> strand = new ArrayList<>();
        Place next = top;
        while (strand.size() < length && places.contains(next) && !taken.contains(next.pos())) {
            strand.add(next.pos());
            next = new Place(next.pos().below(), next.facing());
        }
        return strand;
    }

    // Hangs strands from places taken out of the list at random, and answers how many hang. Each block is drawn for what is
    // under it, so a strand that ends right over another one runs on into it, as one that starts right under another does.
    private static int growStrands(Level level, List<Place> onTrunks, BlockState vine, Set<BlockPos> taken) {
        RandomSource random = level.getRandom();
        Set<Place> places = Set.copyOf(onTrunks);
        int strands = 0;
        while (strands < STRANDS && !onTrunks.isEmpty()) {
            Place top = onTrunks.remove(random.nextInt(onTrunks.size()));
            int length = STRAND_MIN + random.nextInt(STRAND_MAX - STRAND_MIN + 1);
            List<BlockPos> strand = strand(top, places, taken, length);
            for (BlockPos pos : strand) {
                BlockState block = vine.setValue(GrowthBlock.FACING, top.facing());
                level.setBlock(pos, GrowthVineBlock.over(block, level.getBlockState(pos.below())), Block.UPDATE_ALL);
            }
            taken.addAll(strand);
            if (!strand.isEmpty()) {
                strands++;
            }
        }
        return strands;
    }

    // Takes places out of the list at random until count pieces stand or none is left, and answers how many stand. A
    // place can be listed twice, in a corner between two logs or beside a trunk on natural ground.
    private static int grow(Level level, List<Place> places, int count, BlockState piece, Set<BlockPos> taken) {
        RandomSource random = level.getRandom();
        int grown = 0;
        while (grown < count && !places.isEmpty()) {
            Place place = places.remove(random.nextInt(places.size()));
            if (taken.add(place.pos())) {
                level.setBlock(place.pos(), piece.setValue(GrowthBlock.FACING, place.facing()), Block.UPDATE_ALL);
                grown++;
            }
        }
        return grown;
    }
}
