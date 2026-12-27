package com.arryn.frontiermode.boss;

import com.arryn.frontiermode.FrontierKeys;
import com.arryn.satchel.common.ingress.IngressConfig;
import com.arryn.satchel.common.ingress.ModuleSignal;
import com.arryn.satchel.common.jig.guts.ScopeInfo;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.WeakHashMap;

/**
 * {@code neoforge-1.21.1}'s ingress for the boss module: NeoForge's mount, damage, death and join events translated to
 * {@link BossMount}, {@link BossTakingDamage}, {@link BossDamaged}, {@link BossDied} and {@link BossBodyJoining}, with
 * {@link BossConsumers} installed. NeoForge has a damage event for each stage: {@code Pre}, where the amount can still
 * change (before absorption, which a boss does not carry), and {@code Post}, after the health changed. The mod entry
 * registers {@link #build()} through a lambda, so this class loads when the server side boots.
 */
// see wiki frontiermode/architecture/two-lines § Damage stages on each line
public final class BossIngress {

    /**
     * Each boss's health as {@code Pre} saw it, taken by the {@code Post} that follows on the same thread. Weak, so an
     * entity whose hit never reached {@code Post} (a cancelled hit) leaves nothing behind.
     */
    private static final Map<LivingEntity, Float> HEALTH_BEFORE = new WeakHashMap<>();

    private BossIngress() {
    }

    public static IngressConfig build() {
        IngressConfig ingress = new IngressConfig(FrontierKeys.BOSS_INGRESS);
        ingress.consumers(BossConsumers.declare());
        ingress.translate(EntityMountEvent.class, BossMount.class, BossIngress::resolveMountingBoss,
                ForgeBossMount::new);
        ingress.translate(LivingDamageEvent.Pre.class, BossTakingDamage.class, BossIngress::resolveDamagingBoss,
                ForgeBossTakingDamage::new);
        ingress.translate(LivingDamageEvent.Post.class, BossDamaged.class, BossIngress::resolveDamagedBoss,
                ForgeBossDamaged::new);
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

    /**
     * The boss's scope for a hit about to land. It also carries the boss's health to the {@code Post} that follows,
     * which does not have it: the resolver runs on every firing, whether or not anything listens to
     * {@link BossTakingDamage}, so the health is carried for a boss with credit and no armor answer too.
     */
    private static Optional<ScopeInfo> resolveDamagingBoss(LivingDamageEvent.Pre event) {
        Optional<ScopeInfo> scope = BossMarkers.bossScope(event.getEntity());
        if (scope.isPresent()) {
            HEALTH_BEFORE.put(event.getEntity(), event.getEntity().getHealth());
        }
        return scope;
    }

    private static Optional<ScopeInfo> resolveDamagedBoss(LivingDamageEvent.Post event) {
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

    /** {@link BossMount} over NeoForge's mount event, named as Satchel names its own. */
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

    /** {@link BossTakingDamage} over NeoForge's {@code LivingDamageEvent.Pre}. */
    static final class ForgeBossTakingDamage extends ModuleSignal<LivingDamageEvent.Pre, ScopeInfo>
            implements BossTakingDamage {

        ForgeBossTakingDamage(LivingDamageEvent.Pre forgeEvent, ScopeInfo bossScope) {
            super(forgeEvent, bossScope);
        }

        @Override
        public DamageSource source() {
            return nativeEvent().getSource();
        }

        @Override
        public float amount() {
            return nativeEvent().getNewDamage();
        }

        @Override
        public void setAmount(float amount) {
            nativeEvent().setNewDamage(amount);
        }
    }

    /** {@link BossDamaged} over NeoForge's {@code LivingDamageEvent.Post}. */
    static final class ForgeBossDamaged extends ModuleSignal<LivingDamageEvent.Post, ScopeInfo>
            implements BossDamaged {

        private final float healthBefore;

        ForgeBossDamaged(LivingDamageEvent.Post forgeEvent, ScopeInfo bossScope) {
            super(forgeEvent, bossScope);
            Float carried = HEALTH_BEFORE.remove(forgeEvent.getEntity());
            if (carried == null) {
                throw new IllegalStateException("A boss's damage reached Post with no Pre before it (PORT_011)");
            }
            healthBefore = carried;
        }

        @Override
        public DamageSource source() {
            return nativeEvent().getSource();
        }

        /**
         * The event fires after the health changed, so the health before the hit is the one {@code Pre}
         * carried: the smaller of that and the damage that reached the health.
         */
        @Override
        public float healthRemoved() {
            return Math.max(0f, Math.min(healthBefore, nativeEvent().getNewDamage()));
        }
    }

    /** {@link BossDied} over NeoForge's living-death event. */
    static final class ForgeBossDied extends ModuleSignal<LivingDeathEvent, Mob> implements BossDied {

        ForgeBossDied(LivingDeathEvent forgeEvent, Mob mob) {
            super(forgeEvent, mob);
        }
    }

    /** {@link BossBodyJoining} over NeoForge's entity-join event. */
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
