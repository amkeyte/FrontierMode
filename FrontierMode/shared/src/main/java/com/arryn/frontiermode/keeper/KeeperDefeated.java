package com.arryn.frontiermode.keeper;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * A Keeper has been defeated. Posted on Satchel's bus by the Keeper's {@code onDefeat}, first, after the base has
 * marked the record defeated. Not a module event: no loader event is behind it. It runs synchronously on the server
 * thread, in the poster's call. The Sentinel module queues its kill, and the Advancements module grants each earner
 * their advancements.
 *
 * @param level    the level the Keeper was in
 * @param bossId   the Keeper's boss id
 * @param credited the credited player; empty for a defeat with no killer
 * @param body     the Keeper that died; empty on a forced defeat
 * @param earners  who earns the kill: the credited player after a fight, every player within 40 blocks of the heart at
 *                 a pad finish, and none on a forced defeat
 */
// see wiki frontiermode/architecture/keeper/code-map § Keeper events
public record KeeperDefeated(Level level, UUID bossId, Optional<Player> credited, Optional<Mob> body,
                             List<Player> earners) {
}
