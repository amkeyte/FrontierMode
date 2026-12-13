package com.arryn.frontiermode.boss;

import com.arryn.frontiermode.core.EntityScales;
import com.arryn.satchel.common.jig.guts.ScopeInfo;
import com.arryn.satchel.common.jig.mob.MobScope;
import com.arryn.satchel.common.trinket.Trinket;
import com.arryn.satchel.common.util.Ids;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.world.entity.Mob;

/**
 * Makes the entity's hitbox follow the record's {@code scale} (wiki/frontiermode/architecture/boss.md § Abilities), on
 * both sides. The mob was constructed before it was known to be a boss, so its hitbox is still unscaled: at attach it
 * refreshes its dimensions, and the scale source ({@link BossScaleSource}) answers from the record, which is written
 * before interest is pushed. It replaces the refresh the attach handler did and the client's per-tick poll.
 */
public final class BodyScale implements Trinket {

    @Override
    public void onAttach(ScopeInfo info) {
        MobScope scope = info.scopeAs();
        Mob mob = scope.mob();
        float widthBefore = mob.getBbWidth();
        float heightBefore = mob.getBbHeight();
        mob.refreshDimensions();
        // Temporary, until the hitbox after a world re-entry is explained. The scale is asked for after the
        // refresh, so it is the answer the size handler just got, and asking does not change what it got.
        OUT.debug("[Boss] BodyScale.onAttach(): " + (mob.level().isClientSide() ? "client" : "server") + " side, "
                + Ids.shortId(mob.getUUID()) + " scale " + EntityScales.scaleOf(mob) + ", hitbox " + widthBefore
                + " x " + heightBefore + " -> " + mob.getBbWidth() + " x " + mob.getBbHeight());
    }
}
