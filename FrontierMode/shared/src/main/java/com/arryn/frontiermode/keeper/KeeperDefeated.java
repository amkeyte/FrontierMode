package com.arryn.frontiermode.keeper;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;
import java.util.UUID;

/**
 * A Keeper has been defeated (wiki/frontiermode/architecture/keeper.md § Keeper events). Posted on Satchel's bus by
 * the Keeper's {@code onDefeat}, first, after the base has marked the record defeated. Not a module event: it has
 * no native Forge event. It runs synchronously on the server thread, in the poster's call. The Sentinel module
 * queues its kill, and the Advancements module grants
 * the credited player their advancements.
 *
 * @param level    the level the Keeper was in
 * @param bossId   the Keeper's boss id
 * @param credited the credited player; empty for a defeat with no killer
 * @param body     the Keeper that died; empty on a forced defeat
 */
public record KeeperDefeated(Level level, UUID bossId, Optional<Player> credited, Optional<Mob> body) {
}
