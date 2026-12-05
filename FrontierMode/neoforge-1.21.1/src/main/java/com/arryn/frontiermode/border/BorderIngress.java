package com.arryn.frontiermode.border;

import com.arryn.frontiermode.FrontierKeys;
import com.arryn.satchel.common.ingress.IngressConfig;
import com.arryn.satchel.common.ingress.ModuleSignal;
import com.arryn.satchel.common.ingress.Scopes;
import com.arryn.satchel.common.jig.guts.ScopeInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.Optional;

/**
 * {@code neoforge-1.21.1}'s ingress for the border module, server side: NeoForge's player respawn translated to
 * the scoped {@link SicknessRespawn} that {@code BorderPlayerTick} hears on the player's own scope, and its
 * right-click on a block translated to {@link WildsBedUse}, with {@link BorderConsumers} installed. The mod entry registers {@link #build()} through a lambda, so this class loads
 * when the server side boots.
 */
public final class BorderIngress {

    private BorderIngress() {
    }

    public static IngressConfig build() {
        IngressConfig ingress = new IngressConfig(FrontierKeys.BORDER_INGRESS);
        ingress.consumers(BorderConsumers.declare());

        // Scoped to the player's own scope; the Trinket listens for it, so there is no global consumer.
        ingress.translate(PlayerEvent.PlayerRespawnEvent.class, SicknessRespawn.class, BorderIngress::resolveRespawnedScope,
                ForgeSicknessRespawn::new);
        // Lowest priority, without cancelled firings: the blast cannot be undone, so other mods answer the click first.
        ingress.priority(EventPriority.LOWEST).translate(PlayerInteractEvent.RightClickBlock.class, WildsBedUse.class,
                BorderIngress::resolveWildsBed, ForgeWildsBedUse::new);
        return ingress;
    }

    /** A respawn: the respawned player's scope on the border player jig, if it is ready. */
    private static Optional<ScopeInfo> resolveRespawnedScope(PlayerEvent.PlayerRespawnEvent event) {
        return Scopes.of(FrontierKeys.BORDER_PLAYER_JIG, event.getEntity());
    }

    /** A right-click that would use a bed in the Wilds, with the position of its head; empty for any other. */
    private static Optional<BlockPos> resolveWildsBed(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        // 1.21.1 runs a bed's useWithoutItem for the main hand only.
        WildsBedUse.Click click = new WildsBedUse.Click(
                event.getUseBlock().isTrue(),
                event.getUseBlock().isFalse(),
                event.getHand() == InteractionHand.MAIN_HAND,
                player.getMainHandItem().doesSneakBypassUse(event.getLevel(), event.getPos(), player),
                player.getOffhandItem().doesSneakBypassUse(event.getLevel(), event.getPos(), player));
        return WildsBedUse.headOfUsedWildsBed(event.getLevel(), player, event.getPos(), click);
    }

    /** {@link WildsBedUse} over NeoForge's right-click-block event. */
    static final class ForgeWildsBedUse extends ModuleSignal<PlayerInteractEvent.RightClickBlock, BlockPos>
            implements WildsBedUse {

        private final Player player;

        ForgeWildsBedUse(PlayerInteractEvent.RightClickBlock forgeEvent, BlockPos head) {
            super(forgeEvent, head);
            this.player = forgeEvent.getEntity();
        }

        @Override
        public Player player() {
            return player;
        }

        @Override
        public void refuse() {
            nativeEvent().setCancellationResult(InteractionResult.SUCCESS);
            nativeEvent().setCanceled(true);
        }
    }

    /** {@link SicknessRespawn} over NeoForge's player-respawn event. */
    static final class ForgeSicknessRespawn extends ModuleSignal<PlayerEvent.PlayerRespawnEvent, ScopeInfo>
            implements SicknessRespawn {

        private final Player player;

        ForgeSicknessRespawn(PlayerEvent.PlayerRespawnEvent forgeEvent, ScopeInfo scope) {
            super(forgeEvent, scope);
            this.player = forgeEvent.getEntity();
        }

        @Override
        public Player player() {
            return player;
        }
    }
}
