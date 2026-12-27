package com.arryn.frontiermode.keeper;

import com.arryn.satchel.common.ingress.ModuleEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Optional;

/**
 * A player is right-clicking a pad heart: the module's event for the loader's right-click-block event, on both lines,
 * on the server ingress. Its context is the heart's position. Each line's resolver is {@link #clickedHeart}, so every
 * other right-click is dropped before an event is built. {@code KeeperConsumers} is its one consumer.
 */
// see wiki frontiermode/architecture/keeper/pad § The click: PadHeartUse
public interface PadHeartUse extends ModuleEvent<BlockPos> {

    /**
     * The resolver's test: the clicked position, for the main hand of a player who is not a spectator, on a pad heart.
     * Empty for any other click. A spectator is asked about because the loader's event comes before vanilla turns a
     * spectator away.
     */
    static Optional<BlockPos> clickedHeart(Level level, Player player, boolean mainHand, BlockPos clicked) {
        if (!mainHand || player.isSpectator()
                || !level.getBlockState(clicked).is(KeeperRegisters.PAD_HEART.get())) {
            return Optional.empty();
        }
        return Optional.of(clicked);
    }

    /** The player clicking. */
    Player player();

    /** The heart's position. */
    default BlockPos heart() {
        return context();
    }

    /** Ends the click with a success result, so nothing in the player's hand is used. */
    void cancel();
}
