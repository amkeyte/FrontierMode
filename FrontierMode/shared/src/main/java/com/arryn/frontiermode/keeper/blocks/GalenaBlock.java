package com.arryn.frontiermode.keeper.blocks;

import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A full Galena block with veins: the pad's floor, which holds everything up, and {@code galena} itself, which a
 * Keeper passes through.
 */
// see wiki frontiermode/architecture/keeper/pad § The pad's blocks
@PlatformBound(reason = "registration")
@SuppressWarnings("deprecation")
public class GalenaBlock extends Block {

    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private final boolean keepersPass;

    public GalenaBlock(Properties properties, boolean keepersPass) {
        super(properties);
        this.keepersPass = keepersPass;
        registerDefaultState(defaultBlockState().setValue(LIT, Boolean.FALSE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (keepersPass && KeeperPassage.passes(context)) {
            return Shapes.empty();
        }
        return super.getCollisionShape(state, level, pos, context);
    }
}
