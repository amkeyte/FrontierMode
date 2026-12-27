package com.arryn.frontiermode.keeper;

import com.arryn.frontiermode.FrontierKeys;
import com.arryn.frontiermode.boss.BossMarkers;
import com.arryn.satchel.common.ingress.IngressConfig;
import com.arryn.satchel.common.ingress.ModuleSignal;
import com.arryn.satchel.common.jig.guts.ScopeInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.Optional;

/**
 * {@code neoforge-1.21.1}'s ingress for the Keeper module, with {@link KeeperConsumers} installed. NeoForge's
 * pre-conversion event is translated to {@link KeeperConversion}, its change-target event to both
 * {@link KeeperTargetChange} (a boss is the new target) and {@link KeeperTakesTarget} (a boss takes one), and its
 * right-click on a block to {@link PadHeartUse}. The mod entry registers {@link #build()} through a lambda, so this
 * class loads when the server side boots.
 */
// see wiki frontiermode/architecture/keeper/code-map § Class map
public final class KeeperIngress {

    private KeeperIngress() {
    }

    public static IngressConfig build() {
        IngressConfig ingress = new IngressConfig(FrontierKeys.KEEPER_INGRESS);
        ingress.consumers(KeeperConsumers.declare());
        ingress.translate(LivingConversionEvent.Pre.class, KeeperConversion.class, KeeperIngress::resolveConvertingBoss,
                ForgeKeeperConversion::new);
        ingress.translate(LivingChangeTargetEvent.class, KeeperTargetChange.class, KeeperIngress::resolveTargetedBoss,
                ForgeKeeperTargetChange::new);
        ingress.translate(LivingChangeTargetEvent.class, KeeperTakesTarget.class, KeeperIngress::resolveTargetingBoss,
                ForgeKeeperTakesTarget::new);
        // Lowest priority, without cancelled firings: a pad finish cannot be undone, so other mods answer the click first.
        ingress.priority(EventPriority.LOWEST).translate(PlayerInteractEvent.RightClickBlock.class, PadHeartUse.class,
                KeeperIngress::resolvePadHeart, ForgePadHeartUse::new);
        return ingress;
    }

    /** The boss's mob scope, for the mob that would convert; empty when it is not a boss. */
    private static Optional<ScopeInfo> resolveConvertingBoss(LivingConversionEvent.Pre event) {
        return BossMarkers.bossScope(event.getEntity());
    }

    /** The boss's mob scope, for the new target; empty when it is not a boss (or the target is cleared). */
    private static Optional<ScopeInfo> resolveTargetedBoss(LivingChangeTargetEvent event) {
        return BossMarkers.bossScope(event.getNewAboutToBeSetTarget());
    }

    /** The boss's mob scope, for the boss taking a target; empty for any other mob, and for a target being cleared. */
    private static Optional<ScopeInfo> resolveTargetingBoss(LivingChangeTargetEvent event) {
        return event.getNewAboutToBeSetTarget() == null ? Optional.empty() : BossMarkers.bossScope(event.getEntity());
    }

    /** {@link KeeperTakesTarget} over the loader's change-target event. */
    static final class ForgeKeeperTakesTarget extends ModuleSignal<LivingChangeTargetEvent, ScopeInfo>
            implements KeeperTakesTarget {

        ForgeKeeperTakesTarget(LivingChangeTargetEvent forgeEvent, ScopeInfo bossScope) {
            super(forgeEvent, bossScope);
        }

        @Override
        public void cancel() {
            nativeEvent().setCanceled(true);
        }
    }

    /** A main-hand right-click on a pad heart, with its position; empty for any other. */
    private static Optional<BlockPos> resolvePadHeart(PlayerInteractEvent.RightClickBlock event) {
        return PadHeartUse.clickedHeart(event.getLevel(), event.getEntity(),
                event.getHand() == InteractionHand.MAIN_HAND, event.getPos());
    }

    /** {@link PadHeartUse} over the loader's right-click-block event. */
    static final class ForgePadHeartUse extends ModuleSignal<PlayerInteractEvent.RightClickBlock, BlockPos>
            implements PadHeartUse {

        private final Player player;

        ForgePadHeartUse(PlayerInteractEvent.RightClickBlock forgeEvent, BlockPos heart) {
            super(forgeEvent, heart);
            this.player = forgeEvent.getEntity();
        }

        @Override
        public Player player() {
            return player;
        }

        @Override
        public void cancel() {
            nativeEvent().setCancellationResult(InteractionResult.SUCCESS);
            nativeEvent().setCanceled(true);
        }
    }

    /** {@link KeeperConversion} over NeoForge's pre-conversion event, named as Satchel names its own. */
    static final class ForgeKeeperConversion extends ModuleSignal<LivingConversionEvent.Pre, ScopeInfo>
            implements KeeperConversion {

        ForgeKeeperConversion(LivingConversionEvent.Pre forgeEvent, ScopeInfo bossScope) {
            super(forgeEvent, bossScope);
        }

        @Override
        public void cancel() {
            nativeEvent().setCanceled(true);
        }
    }

    /** {@link KeeperTargetChange} over NeoForge's change-target event. */
    static final class ForgeKeeperTargetChange extends ModuleSignal<LivingChangeTargetEvent, ScopeInfo>
            implements KeeperTargetChange {

        ForgeKeeperTargetChange(LivingChangeTargetEvent forgeEvent, ScopeInfo bossScope) {
            super(forgeEvent, bossScope);
        }

        @Override
        public LivingEntity changingMob() {
            return nativeEvent().getEntity();
        }

        @Override
        public void cancel() {
            nativeEvent().setCanceled(true);
        }
    }
}
