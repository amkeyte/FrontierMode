package com.arryn.frontiermode.diorite.blocks;

import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.diorite.common.DioriteRules;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * The Frontier lantern: vanilla's lantern with {@link #LIT}, lit while the Frontier line is within reach on either
 * side. It asks on a scheduled block tick once a second, with no block entity.
 */
// see wiki frontiermode/architecture/diorite-tools § The Frontier lantern
@SuppressWarnings("deprecation")
public class FrontierLanternBlock extends LanternBlock {

    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    /** Game ticks from one look at the line to the next. */
    private static final int CHECK_TICKS = 20;

    public FrontierLanternBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LIT, Boolean.FALSE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LIT);
    }

    // Public on both lines: vanilla's hook is public on one and protected on the other
    // (two-lines.md § Overrides whose form differs). The same holds for tick below.
    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        // A change of this lantern's own state arrives here too, and its tick is already booked.
        if (!oldState.is(this)) {
            level.scheduleTick(pos, this, 1);
        }
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        boolean lit = BorderAPI.frontierLineWithin(level, pos, DioriteRules.frontierLanternReach());
        if (state.getValue(LIT) != lit) {
            level.setBlock(pos, state.setValue(LIT, lit), Block.UPDATE_CLIENTS);
            OUT.debug("[FrontierLantern] " + pos.toShortString() + " lit=" + lit);
        }
        level.scheduleTick(pos, this, CHECK_TICKS);
    }
}
