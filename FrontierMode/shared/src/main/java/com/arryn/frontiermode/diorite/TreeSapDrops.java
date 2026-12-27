package com.arryn.frontiermode.diorite;

import com.arryn.frontiermode.diorite.common.DioriteRules;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/**
 * Tree sap from stripping: each strip has a chance of {@link DioriteRules#treeSapChance()} to pop one tree sap
 * out of the face that was stripped. There is no player test, so a machine holding an axe counts, and so does
 * a player in creative. Vanilla's pop drops nothing while {@code doTileDrops} is off. Hears
 * {@link BlockStripped}.
 */
// see wiki frontiermode/architecture/diorite-tools § Tree sap
public final class TreeSapDrops {

    private TreeSapDrops() {
    }

    public static void onBlockStripped(BlockStripped stripped) {
        if (stripped.level().getRandom().nextDouble() >= DioriteRules.treeSapChance()) {
            return;
        }
        OUT.debug("[Diorite] tree sap from the strip at " + stripped.pos());
        Block.popResourceFromFace(stripped.level(), stripped.pos(), stripped.face(),
                new ItemStack(DioriteRegisters.TREE_SAP.get()));
    }
}
