package com.arryn.frontiermode.border;

import net.minecraft.world.entity.player.Player;

/**
 * A player has crossed from inside the Frontier into the Wilds: the transition the Entry Cue plays on, so a first
 * tick outside after joining counts. Posted on Satchel's bus by {@code BorderPlayerTick}. Not a module event: it
 * has no native loader event. It runs synchronously on the server thread, in the poster's call. The Advancements
 * module grants the player Rule #3.
 *
 * @param player the player who crossed
 */
// see wiki frontiermode/architecture/advancements § How a grant runs
public record WildsEntered(Player player) {
}
