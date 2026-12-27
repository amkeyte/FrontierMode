package com.arryn.frontiermode.keeper.common;

import net.minecraft.world.phys.AABB;

/**
 * How much body a Keeper has to show, as one number: the area of a box's four sides and its top,
 * {@code 2 x (xsize + zsize) x ysize + xsize x zsize}. The box is the body's own, so its hitbox scale is already in it.
 * The number grows with the square of a body's scale, so a body 2.3 times as big has more than five times the surface.
 * Pure, so that the flash's count (on a client) and the fall's burst (on the server) read the same body the same way.
 */
// see wiki frontiermode/architecture/keeper/defeat § The fall: burst and chime,
//     wiki frontiermode/architecture/keeper/code-map § Client-side eyes and flash
public final class BodySurface {

    private BodySurface() {
    }

    /** The area of {@code box}'s four sides and top, in square blocks. */
    public static double of(AABB box) {
        double x = box.getXsize();
        double y = box.getYsize();
        double z = box.getZsize();
        return 2.0 * (x + z) * y + x * z;
    }
}
