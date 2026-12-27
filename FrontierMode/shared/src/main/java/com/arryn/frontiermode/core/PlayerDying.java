package com.arryn.frontiermode.core;

import com.arryn.satchel.common.ingress.ModuleEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;

/**
 * A player is dying, and the death line is not built yet: the module's event for the loader's death event, on both
 * lines. Its context is the player. Each line's resolver passes only a server player, and subscribes at lowest
 * priority, so a death another mod cancelled is not received.
 */
// see wiki frontiermode/architecture/core § Death lines
public interface PlayerDying extends ModuleEvent<Player> {

    /** The player who is dying. */
    default Player player() {
        return context();
    }

    /** What dealt the blow. */
    DamageSource source();
}
