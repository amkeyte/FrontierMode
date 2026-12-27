package com.arryn.frontiermode.advancements;

import com.arryn.frontiermode.FrontierKeys;
import com.arryn.satchel.common.ingress.IngressConfig;
import com.arryn.satchel.common.ingress.ModuleSignal;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import java.util.Optional;

/**
 * {@code neoforge-1.21.1}'s ingress for the advancements module: it installs {@link AdvancementsConsumers} and
 * translates NeoForge's damage event ({@code Post}) into {@link PlayerHurtByMob}. The mod entry registers
 * {@link #build()} through a lambda, server side, so this class loads when the server side boots.
 */
// see wiki frontiermode/architecture/advancements § Registration
public final class AdvancementsIngress {

    private AdvancementsIngress() {
    }

    public static IngressConfig build() {
        IngressConfig ingress = new IngressConfig(FrontierKeys.ADVANCEMENTS_INGRESS);
        ingress.consumers(AdvancementsConsumers.declare());
        // Post: the health has come off, and the amount can no longer change.
        ingress.translate(LivingDamageEvent.Post.class, PlayerHurtByMob.class,
                AdvancementsIngress::resolveHurtByMob, ForgePlayerHurtByMob::new);
        return ingress;
    }

    private static Optional<Player> resolveHurtByMob(LivingDamageEvent.Post event) {
        return PlayerHurtByMob.passes(event.getEntity(), event.getSource().getEntity(), event.getNewDamage())
                ? Optional.of((Player) event.getEntity()) : Optional.empty();
    }

    /** {@link PlayerHurtByMob} over NeoForge's {@code LivingDamageEvent.Post}. */
    static final class ForgePlayerHurtByMob extends ModuleSignal<LivingDamageEvent.Post, Player>
            implements PlayerHurtByMob {

        ForgePlayerHurtByMob(LivingDamageEvent.Post forgeEvent, Player player) {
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
            return nativeEvent().getNewDamage();
        }
    }
}
