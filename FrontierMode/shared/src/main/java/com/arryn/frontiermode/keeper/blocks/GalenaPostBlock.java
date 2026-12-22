package com.arryn.frontiermode.keeper.blocks;

import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A Galena post: vanilla's fence with veins. A Keeper passes through it, a Spider body excepted. */
@PlatformBound(reason = "registration")
@SuppressWarnings("deprecation")
public class GalenaPostBlock extends FenceBlock {

    public GalenaPostBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(GalenaBlock.LIT, Boolean.FALSE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(GalenaBlock.LIT);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (KeeperPassage.passesUnlessSpider(context)) {
            return Shapes.empty();
        }
        return super.getCollisionShape(state, level, pos, context);
    }
}
