package com.arryn.frontiermode.structure.blocks;

import com.arryn.frontiermode.structure.CairnPulse;
import com.arryn.frontiermode.structure.client.CairnAmbientClient;
import com.arryn.frontiermode.keeper.blocks.KeeperPassage;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.NotNull;

/**
 * The Cairn's cap: the top of the 3-block pillar, and the only block of a Cairn that reacts to anything. The two Mossy
 * Cobblestone blocks under it and the 3x3 pad can be mined freely. A right-click and redstone both set off the same
 * pulse, {@link CairnPulse#triggerPulse}.
 *
 * <p>Redstone is plain power, on or off. {@link #POWERED} is there to catch the moment power arrives: dust that holds a
 * charge calls {@link #neighborChanged} again and again while the signal stays the same, and a pulse for every one of
 * those would be spam.
 */
// see wiki frontiermode/architecture/cairn § Redstone, § The pulse
@SuppressWarnings("deprecation")
public class CairnCapBlock extends Block {

    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public CairnCapBlock(Properties props) {
        super(props);
        registerDefaultState(defaultBlockState().setValue(POWERED, Boolean.FALSE));
    }

    /** A Keeper passes through the cap as it does a pad's Galena. */
    // see wiki frontiermode/architecture/keeper/pad § Passing through
    @Override
    public @NotNull VoxelShape getCollisionShape(@NotNull BlockState state, @NotNull BlockGetter level,
                                                 @NotNull BlockPos pos, @NotNull CollisionContext context) {
        if (KeeperPassage.passes(context)) {
            return Shapes.empty();
        }
        return super.getCollisionShape(state, level, pos, context);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(POWERED);
    }

    /**
     * The ambient signal: vanilla calls this on the client, at a random rate, for blocks near the
     * player. The drawing is {@code CairnAmbientClient}, a client class only ever reached from here. No side annotation:
     * vanilla calls it on the client only.
     */
    @Override
    public void animateTick(@NotNull BlockState state, Level level, @NotNull BlockPos pos, @NotNull RandomSource random) {
        if (level.isClientSide) {
            CairnAmbientClient.emit(level, pos, random);
        }
    }

    /**
     * The right-click in the {@code forge-1.20.1} form. It carries no {@code @Override}: on {@code neoforge-1.21.1} the
     * method is gone, and this stays an unused method there, while {@link #useWithoutItem} is the one that applies.
     */
    public @NotNull InteractionResult use(
            @NotNull BlockState state, Level level, @NotNull BlockPos pos, @NotNull Player player,
            @NotNull InteractionHand hand, @NotNull BlockHitResult hit
    ) {
        return pulseOnUse(level, pos);
    }

    /**
     * The right-click in the {@code neoforge-1.21.1} form, with no {@code @Override} for the same reason: on
     * {@code forge-1.20.1} it is a method nothing calls. Both forms call the same shared method.
     */
    public @NotNull InteractionResult useWithoutItem(
            @NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Player player,
            @NotNull BlockHitResult hit
    ) {
        return pulseOnUse(level, pos);
    }

    private static InteractionResult pulseOnUse(Level level, BlockPos pos) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        CairnPulse.triggerPulse(level, pos);
        return InteractionResult.CONSUME;
    }

    @Override
    public void neighborChanged(
            @NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos,
            @NotNull Block neighborBlock, @NotNull BlockPos neighborPos, boolean movedByPiston
    ) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (level.isClientSide) {
            return;
        }

        boolean powered = level.hasNeighborSignal(pos);
        boolean wasPowered = state.getValue(POWERED);
        if (powered == wasPowered) {
            return;
        }

        level.setBlock(pos, state.setValue(POWERED, powered), 2);
        if (powered) {
            CairnPulse.triggerPulse(level, pos);
        }
    }

    /** It reads its neighbors' signal and never gives one. */
    @Override
    public boolean isSignalSource(@NotNull BlockState state) {
        return false;
    }
}
