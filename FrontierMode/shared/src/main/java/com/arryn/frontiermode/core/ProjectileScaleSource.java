package com.arryn.frontiermode.core;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Arrow;

/**
 * The {@link ScaleSource} for an arrow (wiki/frontiermode/architecture/core.md § Arrow scale): an arrow is the size of
 * the mob that shot it, so its scale is its owner's, read through the same lookup and stored nowhere. {@code Arrow}
 * only: the class a Skeleton, a Stray, and a Pillager's or a Piglin's crossbow shoot, tipped or plain. Another type is
 * one more line in the gate.
 *
 * <p>Stateless and side-agnostic, and it tolerates an arrow with no owner (one built by the {@code Entity} constructor,
 * whose owner is set after, or one whose owner the client is not tracking), which reads 1.0. A mob is a boss or a
 * Sentinel and an arrow is neither, so the sources stay exclusive. Registered from {@link CoreModule#init}.
 */
final class ProjectileScaleSource implements ScaleSource {

    /** The cheap gate: an arrow. */
    @Override
    public boolean mayScale(Entity entity) {
        return entity instanceof Arrow;
    }

    @Override
    public float scaleOf(Entity entity) {
        Entity owner = ((Arrow) entity).getOwner();
        return owner == null ? 1.0F : EntityScales.scaleOf(owner);
    }
}
