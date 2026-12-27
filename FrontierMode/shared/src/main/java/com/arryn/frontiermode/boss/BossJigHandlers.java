package com.arryn.frontiermode.boss;

import com.arryn.satchel.common.util.Ids;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;

import java.util.Optional;

/**
 * The consumers of the boss module's {@link BossDied}, which is how a defeat is noticed, and
 * {@link BossBodyJoining}.
 */
final class BossJigHandlers {

    private BossJigHandlers() {
    }

    /**
     * Hands a tracked boss's death to its {@link Boss}. The death event stays the entry because credit needs
     * its damage source; the {@code Boss} settles the death once, asks its kind whether it is a defeat, and
     * runs the defeat or the loss.
     *
     * <p>One death can fire the loader's death event more than once, when several hits land in one tick.
     * {@code markDefeated()} and {@code dematerialize()} refuse the second, so it does nothing.
     */
    // see wiki frontiermode/architecture/boss/lifecycle § What counts as a defeat
    static void onBossDied(BossDied event) {
        Mob mob = event.mob();
        Level level = event.level();

        Optional<Boss> bossOpt = BossAPI.roster(level).flatMap(roster -> roster.bossFor(mob.getUUID()));
        if (bossOpt.isEmpty()) {
            return;
        }

        OUT.debug("[Boss] onBossDied(): received for " + Ids.shortId(mob.getUUID()));
        bossOpt.get().onDeath(mob);
    }

    /**
     * Hands a mob that carries a boss's id to the level's roster, whose next tick looks at whether it is that boss's own
     * body. A roster that is not standing yet looks at every mob in the level on its first tick.
     */
    static void onBossBodyJoining(BossBodyJoining event) {
        BossAPI.roster(event.level()).ifPresent(roster -> roster.bodyJoined(event.mob()));
    }
}
