package com.arryn.frontiermode.border.common.fixture;

import net.minecraft.core.BlockPos;

/**
 * Human-readable formatting helpers for Border feedback.
 * Intentionally presentation-only.
 */
public final class BorderDisplay {

    private BorderDisplay() {}

    /**
     * @param pathIndex this border's position in the canonical path order (0-based), or -1 if the
     *                   border is off-path. Rendered as {@code LEV-<pathIndex>}, or {@code LEV--}
     *                   when off-path -- distinct from {@code LAY}, which is {@link Border#layer()}
     *                   and is definitionally unrelated to path position.
     */
    public static String fullInfo(Border b, int pathIndex) {
        BlockPos c = b.center();

        return b.displayName()
                + " | id=" + b.id()
                + " | C: " + c.getX() + ", " + c.getY() + ", " + c.getZ()
                + " | R:" + b.radius()
                + " | " + levLay(pathIndex, b.layer());
    }

    /**
     * One {@code /border info} line. It leads with the number the index commands take, in place of the name.
     *
     * @param index     this border's position in the level's list, which {@code /border delete <number>} takes.
     * @param pathIndex see {@link #fullInfo(Border, int)}.
     */
    public static String shortInfo(Border b, int index, int pathIndex) {
        BlockPos c = b.center();

        return "idx=" + index
                + " | C: " + c.getX() + ", " + c.getY() + ", " + c.getZ()
                + " | R:" + b.radius()
                + " | " + levLay(pathIndex, b.layer());
    }

    private static String levLay(int pathIndex, int layer) {
        String lev = pathIndex < 0 ? "LEV--" : "LEV-" + pathIndex;
        return lev + "|LAY-" + layer;
    }
}
