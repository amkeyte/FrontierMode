package com.arryn.frontiermode.structure;

import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** What the structure module does when a Cairn's cap is broken: the capstone explosion. */
final class CairnHandlers {

    // Between a slap and a Creeper (3.0). Vanilla hurts and pushes entities within twice the power, so at 1.0 only
    // something standing on the cap would feel it, and at 2.0 it reaches 4 blocks.
    private static final float CAPSTONE_EXPLOSION_POWER = 2.0F;

    private CairnHandlers() {
    }

    /**
     * Explodes a tracked Cairn's cap as it is broken. The break itself is never prevented. Only the cap block reaches
     * here (see {@link CairnCapBroken#passes}).
     */
    // see wiki frontiermode/architecture/cairn § The capstone explosion and block-break detection
    static void onCapBroken(CairnCapBroken broken) {
        OUT.debug("[Structure] CairnCapBroken reached its consumer at " + broken.pos());

        Level level = broken.level();
        BlockPos pos = broken.pos();
        BlockPos anchorPos = pos.below(CairnPlacer.PILLAR_HEIGHT);

        // A cap placed by hand (creative, a command) has no record behind it and does nothing.
        boolean isTrackedCairn = StructureAPI.cairnFixture(level)
                .flatMap(f -> f.getByAnchor(anchorPos))
                .isPresent();
        if (!isTrackedCairn) {
            return;
        }

        // NONE: it hurts whoever broke the cap and damages no block around it.
        level.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                CAPSTONE_EXPLOSION_POWER, Level.ExplosionInteraction.NONE);
    }
}
