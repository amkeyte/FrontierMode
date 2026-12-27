package com.arryn.frontiermode.advancements;

import com.arryn.frontiermode.FrontierKeys;
import com.arryn.satchel.common.ingress.IngressConfig;
import com.arryn.satchel.common.ingress.ModuleSignal;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;

import java.util.Optional;

/**
 * {@code forge-1.20.1}'s ingress for the advancements module: it installs {@link AdvancementsConsumers} and translates
 * Forge's damage event, at the lowest priority, into {@link PlayerHurtByMob}. The mod entry registers {@link #build()}
 * through a lambda, server side, so this class loads when the server side boots.
 */
// see wiki frontiermode/architecture/advancements § Registration
public final class AdvancementsIngress {

    private AdvancementsIngress() {
    }

    public static IngressConfig build() {
        IngressConfig ingress = new IngressConfig(FrontierKeys.ADVANCEMENTS_INGRESS);
        ingress.consumers(AdvancementsConsumers.declare());
        // Lowest, so the amount is what every other listener left.
        ingress.priority(EventPriority.LOWEST).translate(LivingDamageEvent.class, PlayerHurtByMob.class,
                AdvancementsIngress::resolveHurtByMob, ForgePlayerHurtByMob::new);
        return ingress;
    }

    private static Optional<Player> resolveHurtByMob(LivingDamageEvent event) {
        return PlayerHurtByMob.passes(event.getEntity(), event.getSource().getEntity(), event.getAmount())
                ? Optional.of((Player) event.getEntity()) : Optional.empty();
    }

    /** {@link PlayerHurtByMob} over Forge's damage event. */
    static final class ForgePlayerHurtByMob extends ModuleSignal<LivingDamageEvent, Player>
            implements PlayerHurtByMob {

        ForgePlayerHurtByMob(LivingDamageEvent forgeEvent, Player player) {
            super(forgeEvent, player);
        }

        @Override
        public Player player() {
            return (Player) nativeEvent().getEntity();
        }

        @Override
        public Mob attacker() {
            // The resolver answers only for damage whose entity is a mob.
            return (Mob) nativeEvent().getSource().getEntity();
        }

        @Override
        public float amount() {
            return nativeEvent().getAmount();
        }
    }
}
