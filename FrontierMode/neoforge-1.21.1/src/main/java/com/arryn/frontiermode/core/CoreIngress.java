package com.arryn.frontiermode.core;

import com.arryn.frontiermode.FrontierKeys;
import com.arryn.satchel.common.ingress.IngressConfig;
import com.arryn.satchel.common.ingress.ModuleSignal;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.entity.EntityEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import java.util.Optional;

/**
 * {@code neoforge-1.21.1}'s ingress for {@code core}: NeoForge's {@link EntityEvent.Size} translated to
 * {@link HitboxResize}, its {@link EntityJoinLevelEvent} to {@link ProjectileJoining}, its {@link LivingDeathEvent} to
 * {@link PlayerDying} and its {@link LivingDamageEvent.Pre} to {@link PetDying}, with {@link CoreConsumers} installed.
 * The mod entry registers {@link #build()} through a lambda, once for each side.
 */
// see wiki frontiermode/architecture/two-lines § Module events
public final class CoreIngress {

    private CoreIngress() {
    }

    public static IngressConfig build() {
        IngressConfig ingress = new IngressConfig(FrontierKeys.CORE_INGRESS);
        ingress.translate(EntityEvent.Size.class, HitboxResize.class, CoreIngress::resolveScalable,
                ForgeHitboxResize::new);
        ingress.translate(EntityJoinLevelEvent.class, ProjectileJoining.class, CoreIngress::resolveScaledArrow,
                ForgeProjectileJoining::new);
        ingress.consumers(CoreConsumers.declare());
        // Lowest, so a death another mod cancelled is not received.
        ingress.priority(EventPriority.LOWEST).translate(LivingDeathEvent.class, PlayerDying.class,
                CoreIngress::resolveDyingPlayer, ForgePlayerDying::new);
        // The damage event, since a pet's message is built before its death event.
        ingress.priority(EventPriority.LOWEST).translate(LivingDamageEvent.Pre.class, PetDying.class,
                CoreIngress::resolveDyingPet, ForgePetDying::new);
        return ingress;
    }

    /** The cheap filter: an ordinary entity bounces here, before anything is built. */
    private static Optional<Entity> resolveScalable(EntityEvent.Size event) {
        Entity entity = event.getEntity();
        return EntityScales.canBeScaled(entity) ? Optional.of(entity) : Optional.empty();
    }

    /** The cheap filter for a join, which fires for every entity: only a fresh server join of a scaled arrow passes. */
    private static Optional<Arrow> resolveScaledArrow(EntityJoinLevelEvent event) {
        if (!ProjectileJoining.passes(event.loadedFromDisk(), event.getLevel().isClientSide())
                || !(event.getEntity() instanceof Arrow arrow)) {
            return Optional.empty();
        }
        return EntityScales.scaleOf(arrow) != 1.0F ? Optional.of(arrow) : Optional.empty();
    }

    private static Optional<Player> resolveDyingPlayer(LivingDeathEvent event) {
        return event.getEntity() instanceof ServerPlayer ? Optional.of((Player) event.getEntity()) : Optional.empty();
    }

    // Only the hit that kills a player's tame animal, the pet vanilla sends a message about. The damage has not met absorption
    // yet, so it is measured against health and absorption together.
    private static Optional<TamableAnimal> resolveDyingPet(LivingDamageEvent.Pre event) {
        return event.getEntity() instanceof TamableAnimal pet && pet.getOwner() instanceof ServerPlayer
                && event.getNewDamage() >= pet.getHealth() + pet.getAbsorptionAmount() ? Optional.of(pet) : Optional.empty();
    }

    /** {@link ProjectileJoining} over NeoForge's entity-join event. */
    static final class ForgeProjectileJoining extends ModuleSignal<EntityJoinLevelEvent, Arrow>
            implements ProjectileJoining {

        ForgeProjectileJoining(EntityJoinLevelEvent forgeEvent, Arrow arrow) {
            super(forgeEvent, arrow);
        }
    }

    /** {@link PetDying} over NeoForge's damage event. */
    static final class ForgePetDying extends ModuleSignal<LivingDamageEvent.Pre, TamableAnimal> implements PetDying {

        ForgePetDying(LivingDamageEvent.Pre forgeEvent, TamableAnimal pet) {
            super(forgeEvent, pet);
        }

        @Override
        public DamageSource source() {
            return nativeEvent().getSource();
        }
    }

    /** {@link PlayerDying} over NeoForge's death event. */
    static final class ForgePlayerDying extends ModuleSignal<LivingDeathEvent, Player> implements PlayerDying {

        ForgePlayerDying(LivingDeathEvent forgeEvent, Player player) {
            super(forgeEvent, player);
        }

        @Override
        public DamageSource source() {
            return nativeEvent().getSource();
        }
    }

    /** {@link HitboxResize} over NeoForge's size event, named as Satchel names its own. */
    static final class ForgeHitboxResize extends ModuleSignal<EntityEvent.Size, Entity> implements HitboxResize {

        ForgeHitboxResize(EntityEvent.Size forgeEvent, Entity entity) {
            super(forgeEvent, entity);
        }

        @Override
        public EntityDimensions newSize() {
            return nativeEvent().getNewSize();
        }

        @Override
        public void resize(EntityDimensions size) {
            // 1.21's event has one setter: the eye height follows the size.
            nativeEvent().setNewSize(size);
        }
    }
}
