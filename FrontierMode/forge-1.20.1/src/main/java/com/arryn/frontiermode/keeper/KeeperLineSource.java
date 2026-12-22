package com.arryn.frontiermode.keeper;

import com.arryn.frontiermode.keeper.blocks.GalenaBlock;
import com.arryn.frontiermode.keeper.blocks.GalenaPostBlock;
import com.arryn.frontiermode.keeper.blocks.GalenaStairsBlock;
import com.arryn.frontiermode.structure.blocks.CairnCapBlock;
import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.BlockPathTypes;

/**
 * Forge's {@link KeeperLine.Source}. The blocks call themselves a closed iron door to path finding: no mob may pass
 * one unless told it may, and no vanilla mob is.
 */
@PlatformBound(reason = "path finding")
public final class KeeperLineSource implements KeeperLine.Source {

    @Override
    public GalenaBlock galena(BlockBehaviour.Properties properties) {
        return new GalenaBlock(properties, true) {
            @Override
            public BlockPathTypes getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, Mob mob) {
                return BlockPathTypes.DOOR_IRON_CLOSED;
            }
        };
    }

    @Override
    public GalenaPostBlock post(BlockBehaviour.Properties properties) {
        return new GalenaPostBlock(properties) {
            @Override
            public BlockPathTypes getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, Mob mob) {
                return BlockPathTypes.DOOR_IRON_CLOSED;
            }
        };
    }

    @Override
    public GalenaStairsBlock stairs(BlockState base, BlockBehaviour.Properties properties) {
        return new GalenaStairsBlock(base, properties) {
            @Override
            public BlockPathTypes getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, Mob mob) {
                return BlockPathTypes.DOOR_IRON_CLOSED;
            }
        };
    }

    @Override
    public CairnCapBlock cairnCap(BlockBehaviour.Properties properties) {
        return new CairnCapBlock(properties) {
            @Override
            public BlockPathTypes getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, Mob mob) {
                return BlockPathTypes.DOOR_IRON_CLOSED;
            }
        };
    }

    @Override
    public void planThroughGalena(Mob mob, float cost) {
        mob.setPathfindingMalus(BlockPathTypes.DOOR_IRON_CLOSED, cost);
    }
}
