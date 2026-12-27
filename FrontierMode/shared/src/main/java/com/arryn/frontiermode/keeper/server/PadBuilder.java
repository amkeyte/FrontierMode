package com.arryn.frontiermode.keeper.server;

import com.arryn.frontiermode.keeper.KeeperBodies;
import com.arryn.frontiermode.keeper.KeeperRegisters;
import com.arryn.frontiermode.keeper.PadPlanner;
import com.arryn.frontiermode.keeper.blocks.GalenaBlock;
import com.arryn.frontiermode.keeper.common.PadKits;
import com.arryn.frontiermode.keeper.common.fixture.KeeperRecord;
import com.arryn.frontiermode.keeper.common.fixture.PadRecord;
import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** Places a pad's plan in the world, and turns a placed pad's veins on and off. */
// see wiki frontiermode/architecture/keeper/pad § Shape: plan, then build, § Veins
@PlatformBound(reason = "block placement")
public final class PadBuilder {

    // How many blocks of air to clear above the floor at scale 1, so no tree foliage sits on the pad.
    private static final int AIR_CLEARANCE = 4;

    private PadBuilder() {
    }

    /** Blocks of air a body of this scale needs above every floor block: {@code max(4, ceil(4 * scale))}. */
    public static int clearance(float scale) {
        return Math.max(AIR_CLEARANCE, (int) Math.ceil(AIR_CLEARANCE * scale));
    }

    /** Rolls {@code keeper}'s pad from {@code pads} and builds it with its floor at the height of {@code center}. */
    public static PadRecord build(Level level, BlockPos center, KeeperRecord keeper, PadKits pads) {
        ServerLevel server = (ServerLevel) level;
        RandomSource random = server.getRandom();
        return place(server, center, KeeperPads.plan(pads, keeper, random), KeeperBodies.keeperScale(keeper), random);
    }

    // Every block is placed lit. The room is cleared up to the tallest kit first, since a kit is placed without its empty
    // cells.
    private static PadRecord place(ServerLevel level, BlockPos center, PadPlanner.Plan plan, float scale,
                                   RandomSource random) {
        BlockPos min = center.offset(-plan.west(), 0, -plan.north());
        BlockPos max = center.offset(plan.east(), 0, plan.south());
        BlockState floor = KeeperRegisters.PAD_FLOOR.get().defaultBlockState().setValue(GalenaBlock.LIT, true);
        int height = plan.kits().stream()
                .mapToInt(placed -> KeeperPads.kit(level, placed.kit().name()).getSize().getY())
                .max().orElse(0);
        int clearance = Math.max(clearance(scale), height);
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int z = min.getZ(); z <= max.getZ(); z++) {
                BlockPos cell = new BlockPos(x, center.getY(), z);
                level.setBlock(cell, floor, Block.UPDATE_ALL);
                for (int up = 1; up <= clearance; up++) {
                    level.setBlock(cell.above(up), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }

        for (PadPlanner.Placed placed : plan.kits()) {
            placeKit(level, min, max, placed, random);
        }
        PadRecord pad = new PadRecord(center, min, max.above(height), plan.core(), plan.width(), true);
        setLit(level, pad, true);
        return pad;
    }

    // A kit is built as the north-west corner; the other three corners place it mirrored, so fences and stairs turn
    // with it. Its empty cells are skipped: two kits may share the middle row, and neither erases the other there.
    private static void placeKit(ServerLevel level, BlockPos min, BlockPos max, PadPlanner.Placed placed,
                                 RandomSource random) {
        StructureTemplate template = KeeperPads.kit(level, placed.kit().name());
        StructurePlaceSettings settings = new StructurePlaceSettings()
                .addProcessor(BlockIgnoreProcessor.STRUCTURE_AND_AIR);
        BlockPos origin = switch (placed.corner()) {
            case NORTH_WEST -> min;
            case NORTH_EAST -> {
                settings.setMirror(Mirror.FRONT_BACK);
                yield new BlockPos(max.getX(), min.getY(), min.getZ());
            }
            case SOUTH_WEST -> {
                settings.setMirror(Mirror.LEFT_RIGHT);
                yield new BlockPos(min.getX(), min.getY(), max.getZ());
            }
            case SOUTH_EAST -> {
                settings.setRotation(Rotation.CLOCKWISE_180);
                yield new BlockPos(max.getX(), min.getY(), max.getZ());
            }
        };
        origin = origin.above();
        template.placeInWorld(level, origin, origin, settings, random, Block.UPDATE_ALL);
    }

    /** Sets the veins of every Galena block in {@code pad}'s box. The caller has confirmed it is loaded. */
    public static void setLit(Level level, PadRecord pad, boolean lit) {
        for (BlockPos pos : BlockPos.betweenClosed(pad.min(), pad.max())) {
            BlockState state = level.getBlockState(pos);
            if (KeeperRegisters.isVeined(state) && state.getValue(GalenaBlock.LIT) != lit) {
                level.setBlock(pos, state.setValue(GalenaBlock.LIT, lit), Block.UPDATE_CLIENTS);
            }
        }
    }
}
