package com.arryn.frontiermode.boss;

import com.arryn.satchel.common.ingress.ModuleEvent;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;

/**
 * A mob that carries a boss's id is joining a level: the boss module's event for the loader's entity-join event, on
 * both lines. Its context is the mob. Each line's resolver passes only a mob {@link #passes}, so every other entity is
 * dropped before an event is built, and the ingress is {@code SERVER}, so a join on the client's thread never reaches
 * it. {@link BossJigHandlers#onBossBodyJoining} is its one consumer.
 *
 * <p>A new body is given its id after it has joined, so what comes here was loaded with its chunk, copied, or brought from
 * another level.
 *
 * <p>It offers no veto. Valid only during dispatch.
 */
// see wiki frontiermode/architecture/boss/held-bodies § An extra body
public interface BossBodyJoining extends ModuleEvent<Mob> {

    /** The resolver's test, for a join, which fires for every entity: the type is asked first, and then the mob's own data. */
    static boolean passes(Mob mob) {
        return BossMarkers.isEligible(mob) && BossData.bossId(mob).isPresent();
    }

    /** The body that is joining the level. */
    default Mob mob() {
        return context();
    }

    /** The level it is joining. */
    Level level();
}
