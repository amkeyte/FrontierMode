package com.arryn.frontiermode.keeper.blocks;

import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Galena stairs: vanilla's stairs with veins. A Keeper passes through them. */
@PlatformBound(reason = "registration")
@SuppressWarnings("deprecation")
public class GalenaStairsBlock extends StairBlock {

    public GalenaStairsBlock(BlockState base, Properties properties) {
        super(base, properties);
        registerDefaultState(defaultBlockState().setValue(GalenaBlock.LIT, Boolean.FALSE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(GalenaBlock.LIT);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (KeeperPassage.passes(context)) {
            return Shapes.empty();
        }
        return super.getCollisionShape(state, level, pos, context);
    }
}
