package com.arryn.frontiermode.boss;

import com.arryn.frontiermode.FrontierKeys;
import com.arryn.satchel.common.ingress.IngressConfig;
import com.arryn.satchel.common.ingress.ModuleSignal;
import com.arryn.satchel.common.jig.guts.ScopeInfo;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;

import java.util.Objects;
import java.util.Optional;

/**
 * {@code forge-1.20.1}'s ingress for the boss module: Forge's mount, damage, death and join events translated to
 * {@link BossMount}, {@link BossTakingDamage}, {@link BossDamaged}, {@link BossDied} and {@link BossBodyJoining}, with
 * {@link BossConsumers} installed. Forge has one damage event, so the two damage stages are two translations of it at
 * two priorities. The mod entry registers {@link #build()} through a lambda, so this class loads when the server side
 * boots.
 */
// see wiki frontiermode/architecture/two-lines § Damage stages on each line
public final class BossIngress {

    private BossIngress() {
    }

    public static IngressConfig build() {
        IngressConfig ingress = new IngressConfig(FrontierKeys.BOSS_INGRESS);
        ingress.consumers(BossConsumers.declare());
        ingress.translate(EntityMountEvent.class, BossMount.class, BossIngress::resolveMountingBoss,
                ForgeBossMount::new);
        // Normal priority: the stage where the amount can still be changed.
        ingress.translate(LivingDamageEvent.class, BossTakingDamage.class, BossIngress::resolveDamagedBoss,
                ForgeBossTakingDamage::new);
        // Lowest, so the amount is what every other listener left.
        ingress.priority(EventPriority.LOWEST).translate(
                LivingDamageEvent.class, BossDamaged.class, BossIngress::resolveDamagedBoss, ForgeBossDamaged::new);
        ingress.translate(LivingDeathEvent.class, BossDied.class, BossIngress::resolveDyingBody, ForgeBossDied::new);
        ingress.translate(EntityJoinLevelEvent.class, BossBodyJoining.class, BossIngress::resolveJoiningBody,
                ForgeBossBodyJoining::new);
        return ingress;
    }

    /** The boss's mob scope, for the entity mounting or the entity being mounted; empty when neither is a boss. */
    private static Optional<ScopeInfo> resolveMountingBoss(EntityMountEvent event) {
        return BossMarkers.bossScope(event.getEntityMounting())
                .or(() -> BossMarkers.bossScope(event.getEntityBeingMounted()));
    }

    private static Optional<ScopeInfo> resolveDamagedBoss(LivingDamageEvent event) {
        return BossMarkers.bossScope(event.getEntity());
    }

    /** The filter for a death, which fires for every entity: the mob for a mob of a kind some boss can have as its body. */
    private static Optional<Mob> resolveDyingBody(LivingDeathEvent event) {
        if (event.getEntity() instanceof Mob mob && BossMarkers.isEligible(mob)) {
            return Optional.of(mob);
        }
        return Optional.empty();
    }

    private static Optional<Mob> resolveJoiningBody(EntityJoinLevelEvent event) {
        return event.getEntity() instanceof Mob mob && BossBodyJoining.passes(mob) ? Optional.of(mob) : Optional.empty();
    }

    /** {@link BossMount} over Forge's mount event. */
    static final class ForgeBossMount extends ModuleSignal<EntityMountEvent, ScopeInfo> implements BossMount {

        ForgeBossMount(EntityMountEvent forgeEvent, ScopeInfo bossScope) {
            super(forgeEvent, bossScope);
        }

        @Override
        public boolean isMounting() {
            return nativeEvent().isMounting();
        }

        @Override
        public void cancel() {
            nativeEvent().setCanceled(true);
        }
    }

    /** {@link BossTakingDamage} over Forge's damage event, as it stands at normal priority. */
    static final class ForgeBossTakingDamage extends ModuleSignal<LivingDamageEvent, ScopeInfo>
            implements BossTakingDamage {

        ForgeBossTakingDamage(LivingDamageEvent forgeEvent, ScopeInfo bossScope) {
            super(forgeEvent, bossScope);
        }

        @Override
        public DamageSource source() {
            return nativeEvent().getSource();
        }

        @Override
        public float amount() {
            return nativeEvent().getAmount();
        }

        @Override
        public void setAmount(float amount) {
            nativeEvent().setAmount(amount);
        }
    }

    /** {@link BossDamaged} over Forge's damage event, as it stands at the lowest priority. */
    static final class ForgeBossDamaged extends ModuleSignal<LivingDamageEvent, ScopeInfo> implements BossDamaged {

        ForgeBossDamaged(LivingDamageEvent forgeEvent, ScopeInfo bossScope) {
            super(forgeEvent, bossScope);
        }

        @Override
        public DamageSource source() {
            return nativeEvent().getSource();
        }

        /** Forge's event fires before the health changes and does not cap the amount, so the cap is applied here. */
        @Override
        public float healthRemoved() {
            LivingEntity entity = nativeEvent().getEntity();
            return Math.max(0f, Math.min(nativeEvent().getAmount(), entity.getHealth()));
        }
    }

    /** {@link BossDied} over Forge's living-death event. */
    static final class ForgeBossDied extends ModuleSignal<LivingDeathEvent, Mob> implements BossDied {

        ForgeBossDied(LivingDeathEvent forgeEvent, Mob mob) {
            super(forgeEvent, mob);
        }
    }

    /** {@link BossBodyJoining} over Forge's entity-join event. */
    static final class ForgeBossBodyJoining extends ModuleSignal<EntityJoinLevelEvent, Mob> implements BossBodyJoining {

        private final Level level;

        ForgeBossBodyJoining(EntityJoinLevelEvent forgeEvent, Mob mob) {
            super(forgeEvent, mob);
            this.level = Objects.requireNonNull(forgeEvent.getLevel(), "level");
        }

        @Override
        public Level level() {
            return level;
        }
    }
}
