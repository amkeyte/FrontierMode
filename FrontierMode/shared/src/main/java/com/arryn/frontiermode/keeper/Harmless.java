package com.arryn.frontiermode.keeper;

import com.arryn.satchel.common.jig.guts.ScopeInfo;
import com.arryn.satchel.common.jig.mob.MobScope;
import com.arryn.satchel.common.trinket.Ticking;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;

/**
 * On Peaceful a Keeper takes no target, a Keeper ability the Keeper kind subscribes on the server. Every attack a
 * Keeper body has starts from a target, so refusing one is enough. It cancels {@link KeeperTakesTarget}, and on its
 * tick clears a target already held, so a world turned Peaceful mid-fight ends the fight. On any other difficulty it
 * does nothing.
 */
// see wiki frontiermode/architecture/keeper/pad § It harms no one: Harmless
public final class Harmless implements Ticking {

    @Override
    public void onAttach(ScopeInfo info) {
        MobScope scope = info.scopeAs();
        Mob mob = scope.mob();
        info.listenFor(KeeperTakesTarget.class, event -> {
            if (peaceful(mob)) {
                event.cancel();
            }
        });
    }

    @Override
    public void onTickAfter(ScopeInfo info) {
        MobScope scope = info.scopeAs();
        Mob mob = scope.mob();
        if (mob.getTarget() != null && peaceful(mob)) {
            mob.setTarget(null);
        }
    }

    private static boolean peaceful(Mob mob) {
        return mob.level().getDifficulty() == Difficulty.PEACEFUL;
    }
}
