package com.arryn.frontiermode.advancements;

import com.arryn.satchel.common.ingress.ModuleEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

/**
 * A player is losing health to a mob's hit: the advancements module's event for the loader's damage event, server
 * only, at the stage where the amount is what armor, magic and absorption left. Its context is the hurt player. It is
 * react only. A hit a shield blocks, or one absorption takes whole, costs no health and is not one.
 */
// see wiki frontiermode/architecture/advancements § Registration
public interface PlayerHurtByMob extends ModuleEvent<Player> {

    /** The player being hurt. */
    Player player();

    /** The mob the damage is from: for an arrow or fangs the one that made them. */
    Mob attacker();

    /** The health coming off. */
    float amount();

    /** Each line's resolver test. */
    static boolean passes(Entity hurt, Entity attacker, float amount) {
        return hurt instanceof Player && attacker instanceof Mob && amount > 0f;
    }
}
