package com.arryn.frontiermode.keeper.blocks;

import com.arryn.frontiermode.boss.BossMarkers;
import com.arryn.frontiermode.keeper.KeeperKind;
import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;

/**
 * Whether a collision question comes from a Keeper's body, which a Galena block and the Cairn's cap answer with an
 * empty shape. Both sides answer the same.
 */
// see wiki frontiermode/architecture/keeper/pad § Passing through
@PlatformBound(reason = "entity")
public final class KeeperPassage {

    private KeeperPassage() {
    }

    public static boolean passes(CollisionContext context) {
        return keeperOf(context) != null;
    }

    /** As {@link #passes}, but a Keeper with a Spider body does not: it climbs the block as spiders do. */
    public static boolean passesUnlessSpider(CollisionContext context) {
        Entity keeper = keeperOf(context);
        return keeper != null && !(keeper instanceof Spider);
    }

    private static Entity keeperOf(CollisionContext context) {
        if (!(context instanceof EntityCollisionContext entityContext)) {
            return null;
        }
        Entity entity = entityContext.getEntity();
        if (entity == null || !BossMarkers.kindOf(entity).map(KeeperKind.KEY::equals).orElse(false)) {
            return null;
        }
        return entity;
    }
}
