package com.arryn.frontiermode.diorite;

import com.arryn.satchel.common.ingress.ModuleEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.Supplier;

/**
 * An axe is stripping a block: the diorite module's event for the loader's tool-modification event, on both lines, on
 * the server ingress. Its context is the block's position. Each line's resolver only reads the loader event's values
 * and hands them to {@link #strips}, which holds the whole decision. Heard by {@code TreeSapDrops}. It is posted as
 * the loader's event fires, a moment before the axe sets the stripped block.
 */
// see wiki frontiermode/architecture/diorite-tools § Tree sap
public interface BlockStripped extends ModuleEvent<BlockPos> {

    /**
     * Whether a firing strips a block. The action is the axe's strip and the firing is not a dry run (other code asks
     * "would this strip?" with one), and the block it strips to is a different block from the one there: the event's
     * {@code result} if an earlier listener changed it (null is no strip), and otherwise the block's own answer,
     * asked only then.
     *
     * @param original    the block state the event was fired for
     * @param result      the event's final state, {@code original} while no listener has changed it
     * @param blockAnswer what the block itself says it strips to, asked as a dry run; null for nothing
     */
    static boolean strips(boolean axeStrip, boolean dryRun, BlockState original, BlockState result,
                          Supplier<BlockState> blockAnswer) {
        if (!axeStrip || dryRun) {
            return false;
        }
        BlockState stripped = result != original ? result : blockAnswer.get();
        return stripped != null && stripped.getBlock() != original.getBlock();
    }

    /** The level the block is in. */
    Level level();

    /** The face the axe was used on. */
    Direction face();

    /** The block's position. */
    default BlockPos pos() {
        return context();
    }
}
