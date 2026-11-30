package com.arryn.frontiermode.border;

import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A bed used in the Wilds does what a bed does in the Nether: both halves are removed and the head's position
 * explodes, with vanilla's power, fire, block damage and damage source, and the respawn point stays where it was.
 * Hears {@link WildsBedUse}. On Peaceful there is no blast and the click is only refused.
 * See wiki/frontiermode/architecture/wilds.md#beds.
 */
public final class WildsBeds {

    // Vanilla's own figure for a bed used where beds do not work.
    private static final float BLAST_POWER = 5.0F;

    private WildsBeds() {
    }

    public static void onBedUse(WildsBedUse use) {
        Level level = use.player().level();
        BlockPos head = use.head();
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            OUT.debug("[Border] bed used in the Wilds at " + head + " on Peaceful: refused, no blast");
        } else {
            OUT.debug("[Border] bed used in the Wilds at " + head + ": it explodes");
            explode(level, head);
        }
        use.refuse();
    }

    /** The Nether branch of vanilla's {@code BedBlock}: remove the head and then the foot, explode at the head. */
    private static void explode(Level level, BlockPos head) {
        BlockState state = level.getBlockState(head);
        level.removeBlock(head, false);
        BlockPos foot = head.relative(state.getValue(BedBlock.FACING).getOpposite());
        if (level.getBlockState(foot).is(state.getBlock())) {
            level.removeBlock(foot, false);
        }
        Vec3 center = head.getCenter();
        level.explode(null, level.damageSources().badRespawnPointExplosion(center), null, center, BLAST_POWER, true,
                Level.ExplosionInteraction.BLOCK);
    }
}
