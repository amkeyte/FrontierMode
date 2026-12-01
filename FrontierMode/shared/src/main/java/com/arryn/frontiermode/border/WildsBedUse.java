package com.arryn.frontiermode.border;

import com.arryn.satchel.common.ingress.ModuleEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;

import java.util.Optional;

/**
 * A player is using a bed in the Wilds: the border module's event for the loader's right-click-block event, on both
 * lines, on the server ingress. Its context is the position of the bed's head, whichever half was clicked. Each line's
 * resolver is {@link #headOfUsedWildsBed}, so every other right-click is dropped before an event is built.
 * {@code WildsBeds} is its one consumer. See wiki/frontiermode/architecture/wilds.md#beds.
 */
public interface WildsBedUse extends ModuleEvent<BlockPos> {

    /**
     * The resolver's test: the head of the bed this click would use in the Wilds, or empty. The event fires on every
     * right-click on any block, so the block is read first. Then the cases where vanilla never runs the bed's own use:
     * another listener has denied the block's use, a spectator, and a sneaking player with an item in either hand.
     * Then the head, as {@code BedBlock} finds it: the clicked half, or the block it faces, and nothing if the head is
     * gone. The Wilds query comes last.
     *
     * @param blockUseDenied whether the loader event, as this listener hears it, denies the block's use
     */
    static Optional<BlockPos> headOfUsedWildsBed(Level level, Player player, BlockPos clicked, boolean blockUseDenied) {
        BlockState state = level.getBlockState(clicked);
        if (!(state.getBlock() instanceof BedBlock)) {
            return Optional.empty();
        }
        if (blockUseDenied || player.isSpectator()) {
            return Optional.empty();
        }
        boolean holdsAnItem = !player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty();
        if (player.isSecondaryUseActive() && holdsAnItem) {
            return Optional.empty();
        }
        BlockPos head = clicked;
        if (state.getValue(BedBlock.PART) != BedPart.HEAD) {
            head = clicked.relative(state.getValue(BedBlock.FACING));
            if (!level.getBlockState(head).is(state.getBlock())) {
                return Optional.empty();
            }
        }
        return BorderAPI.frontierDistanceAt(level, head) > 0 ? Optional.of(head) : Optional.empty();
    }

    /** The player using the bed. */
    Player player();

    /** The position of the bed's head. */
    default BlockPos head() {
        return context();
    }

    /** Ends the click with a success result, so the bed's own use never runs: no sleep and no respawn point. */
    void refuse();
}
