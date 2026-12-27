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
 * {@code WildsBeds} is its one consumer.
 */
// see wiki frontiermode/architecture/wilds § Beds
public interface WildsBedUse extends ModuleEvent<BlockPos> {

    /**
     * The values of one click that only the loader's event can answer, read off it by each line's resolver with no
     * logic of its own. A record, so each call site names the values and cannot swap two.
     *
     * @param useForced        a listener forced the block's use
     * @param useDenied        a listener denied the block's use
     * @param handUsesBlock    this line runs a block's own use for the clicked hand
     * @param mainBypassesSneak the main hand's stack's {@code doesSneakBypassUse} at the clicked block
     * @param offBypassesSneak  the off hand's stack's {@code doesSneakBypassUse} at the clicked block
     */
    record Click(boolean useForced, boolean useDenied, boolean handUsesBlock, boolean mainBypassesSneak,
                 boolean offBypassesSneak) {
    }

    /**
     * The resolver's test: the head of the bed this click would use in the Wilds, or empty. The event fires on every
     * right-click on any block, so the block is read first. Then the gate both lines' {@code
     * ServerPlayerGameMode.useItemOn} write: a spectator never uses it, and otherwise the bed's own use runs when the
     * line runs a block's use for this hand and either a listener forced it, or none denied it and the sneak gate does
     * not stand. The sneak gate stands for a sneaking player holding an item in either hand, unless both hands' stacks
     * let the sneak through. The line reads {@code click}'s values off its event; the test reads the player's sneak and
     * hands itself. Then the head, as {@code BedBlock} finds it: the clicked half, or the block it faces, and nothing if
     * the head is gone. The Wilds query comes last.
     */
    static Optional<BlockPos> headOfUsedWildsBed(Level level, Player player, BlockPos clicked, Click click) {
        BlockState state = level.getBlockState(clicked);
        if (!(state.getBlock() instanceof BedBlock)) {
            return Optional.empty();
        }
        if (player.isSpectator()) {
            return Optional.empty();
        }
        boolean holdsAnItem = !player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty();
        boolean sneakGate = player.isSecondaryUseActive() && holdsAnItem
                && !(click.mainBypassesSneak() && click.offBypassesSneak());
        boolean blockUseRuns = click.handUsesBlock() && (click.useForced() || (!click.useDenied() && !sneakGate));
        if (!blockUseRuns) {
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
