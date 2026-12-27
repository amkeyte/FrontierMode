package com.arryn.frontiermode.core;

import net.minecraft.world.entity.Mob;

/**
 * Removes a mob with vanilla's death puff and nothing else: no drops, no experience, no death event. Boss uses it for a
 * body whose record is defeated and for the copy a dimension change leaves behind; the Sentinel module uses it for a
 * Sentinel whose boss is gone. Server thread only.
 */
// see wiki frontiermode/architecture/core
public final class Dismissal {

    private Dismissal() {
    }

    /**
     * Discards {@code mob} with vanilla's death puff (entity event 60). {@code discard()}, not {@code kill()}, so the
     * real-death handlers do not run.
     */
    public static void dismiss(Mob mob) {
        mob.level().broadcastEntityEvent(mob, (byte) 60);
        mob.discard();
    }
}
