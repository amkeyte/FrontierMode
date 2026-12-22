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
 * Cairn's own cap block -- the top of the 3-block pillar, and the only block in a Cairn that
 * reacts to anything (the two Mossy Cobblestone base blocks and the 3x3 pad are freely minable,
 * no consequence). Right-click and redstone both trigger the identical pulse handler, per
 * wiki/frontiermode/architecture/cairn.md#the-pulse -- both hooks come free on a custom
 * {@code Block} subclass, no Forge event or Satchel signal needed (see cairn.md#redstone).
 *
 * <p>Redstone input shape (plain power, not comparator-style) and the exact powered-state
 * bookkeeping are this class's own build decision -- cairn.md's own "Redstone" section leaves
 * the exact input shape open ("Lead Dev's to confirm"). {@link #POWERED} exists purely to
 * edge-detect "just became powered" inside {@link #neighborChanged} -- redstone dust holding a
 * charge fires {@code neighborChanged} repeatedly while nothing about the actual signal changes,
 * and re-triggering the pulse on every one of those would read as spam, not a single event.
 */
@SuppressWarnings("deprecation")
public class CairnCapBlock extends Block {

    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public CairnCapBlock(Properties props) {
        super(props);
        registerDefaultState(defaultBlockState().setValue(POWERED, Boolean.FALSE));
    }

    /** A Keeper passes through the cap as it does a pad's Galena (keeper/pad.md § Passing through). */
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

    /** Reads neighbor signal only -- never emits one of its own. */
    @Override
    public boolean isSignalSource(@NotNull BlockState state) {
        return false;
    }
}
