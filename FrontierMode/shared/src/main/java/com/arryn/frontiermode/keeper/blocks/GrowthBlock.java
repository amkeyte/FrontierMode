package com.arryn.frontiermode.keeper.blocks;

import com.arryn.frontiermode.keeper.server.AmethystGrowth;
import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A piece of a milestone Keeper's amethyst growth: a mushroom or a crystal, which differ only in how they look, or a
 * vine, which is a {@link GrowthVineBlock}. It breaks when what it holds to is gone, and never spreads.
 * {@link AmethystGrowth} puts it in the world and schedules the tick that shatters it.
 */
// see wiki frontiermode/architecture/keeper/growth § The pieces
@PlatformBound(reason = "registration")
@SuppressWarnings("deprecation")
public class GrowthBlock extends Block {

    /** The direction the piece points, away from what it holds to. Nothing hangs from a ceiling. */
    public static final DirectionProperty FACING =
            DirectionProperty.create("facing", direction -> direction != Direction.DOWN);

    // Only what is drawn around a piece being looked at: it has no collision.
    private static final VoxelShape ON_GROUND = Block.box(4.0, 0.0, 4.0, 12.0, 8.0, 12.0);
    private static final VoxelShape POINTS_NORTH = Block.box(0.0, 0.0, 15.0, 16.0, 16.0, 16.0);
    private static final VoxelShape POINTS_SOUTH = Block.box(0.0, 0.0, 0.0, 16.0, 16.0, 1.0);
    private static final VoxelShape POINTS_WEST = Block.box(15.0, 0.0, 0.0, 16.0, 16.0, 16.0);
    private static final VoxelShape POINTS_EAST = Block.box(0.0, 0.0, 0.0, 1.0, 16.0, 16.0);

    public GrowthBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.UP));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case NORTH -> POINTS_NORTH;
            case SOUTH -> POINTS_SOUTH;
            case WEST -> POINTS_WEST;
            case EAST -> POINTS_EAST;
            default -> ON_GROUND;
        };
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        BlockPos holdsTo = pos.relative(facing.getOpposite());
        return level.getBlockState(holdsTo).isFaceSturdy(level, holdsTo, facing);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
                                  BlockPos pos, BlockPos neighborPos) {
        if (direction == state.getValue(FACING).getOpposite() && !state.canSurvive(level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    /** The piece shatters: nothing but {@link AmethystGrowth#shatter} schedules a tick for one. */
    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.destroyBlock(pos, false);
    }

    /** A piece with no Keeper to stand for goes without a sound. Never calls {@code super}, which may call {@link #tick}. */
    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (AmethystGrowth.isLeftOver(level, pos)) {
            level.removeBlock(pos, false);
        }
    }
}
