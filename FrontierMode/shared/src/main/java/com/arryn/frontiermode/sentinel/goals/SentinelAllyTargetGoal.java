package com.arryn.frontiermode.sentinel.goals;

import com.arryn.frontiermode.difficulty.server.DifficultyAPI;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;

/**
 * A Sentinel attacks an ally it can see (an iron golem or a tamed wolf) ahead of anything else, the
 * alert to defend its boss included. A nearest-attackable target goal at the highest priority, so it
 * takes over whenever an ally is in view and lets go when none is. Goals aren't saved with a mob, so
 * {@link #addTo} runs on every join of a Sentinel and is idempotent.
 */
// see wiki frontiermode/architecture/sentinels/behavior § Defending the boss
public final class SentinelAllyTargetGoal extends NearestAttackableTargetGoal<LivingEntity> {

    // Vanilla's own interval for a player-targeting goal; line of sight required, reach not.
    private static final int CHECK_INTERVAL = 10;
    // Lower runs first. Vanilla's HurtByTargetGoal is 1 and the player-targeting goal 2.
    private static final int PRIORITY = 0;

    private SentinelAllyTargetGoal(Mob mob) {
        super(mob, LivingEntity.class, CHECK_INTERVAL, true, false, DifficultyAPI::isAlly);
    }

    /** Gives {@code sentinel} the goal unless it already has it. */
    public static void addTo(Mob sentinel) {
        boolean present = sentinel.targetSelector.getAvailableGoals().stream()
                .anyMatch(wrapped -> wrapped.getGoal() instanceof SentinelAllyTargetGoal);
        if (!present) {
            sentinel.targetSelector.addGoal(PRIORITY, new SentinelAllyTargetGoal(sentinel));
        }
    }
}
