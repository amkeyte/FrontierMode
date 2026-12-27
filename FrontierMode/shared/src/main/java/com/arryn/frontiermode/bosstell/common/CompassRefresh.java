package com.arryn.frontiermode.bosstell.common;

import com.arryn.frontiermode.bosstell.items.AmethystCompassItem;
import com.arryn.frontiermode.bosstell.server.EndGateways;
import com.arryn.satchel.common.jig.guts.ScopeInfo;
import com.arryn.satchel.common.jig.player.PlayerScope;
import com.arryn.satchel.common.trinket.Ticking;
import com.arryn.satchel.common.util.out.OUT;
import com.arryn.satchel.common.util.schedule.TickThrottler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.function.Consumer;

/**
 * Looks after every compass a player currently holds, on that player's own tick. Every tick it counts their enchants,
 * and once a second it refreshes them, after {@link EndGateways} has remembered the gateway near a player in the End. A
 * Trinket contributed to the player host: the Trinket itself is neither saved nor synced, so it needs no bundle and no
 * jig.
 *
 * <p>Only refreshes what is actively held: a dropped or chested compass is not watched by anyone until
 * it is picked back up. It does not ask whose compass it is, so one is right the moment its owner has it back.
 * The player's scope outlives death, respawn and a dimension change and looks its player up fresh on
 * every call, so one instance serves a player for the whole login.
 */
// see wiki frontiermode/architecture/special-compass § Live refresh and the pickup block
public final class CompassRefresh implements Ticking {

    private static final int REFRESH_INTERVAL_TICKS = 20;

    private TickThrottler throttler;

    @Override
    public void onAttach(ScopeInfo info) {
        OUT.debug("[BossTell] CompassRefresh attached to " + info.debugName());
    }

    @Override
    public void onTickAfter(ScopeInfo info) {
        PlayerScope scope = info.scopeAs();
        Player player = scope.player();

        // Every tick, and on the cursor too: what an anvil gives has to pass through one of these before it can go back in for
        // the next book, and a refresh once a second would miss the books in between. Before the refresh, which reads it.
        forEachCompass(player, AmethystCompassItem::countEnchants);
        ifCompass(player.containerMenu.getCarried(), AmethystCompassItem::countEnchants);

        if (throttler == null) {
            //noinspection resource
            throttler = new TickThrottler(REFRESH_INTERVAL_TICKS, player.level()::getGameTime);
        }
        if (!throttler.allow()) {
            return;
        }

        // For every player, with a compass or without, and first, so one enchanted in this same second has its gateway.
        EndGateways.remember(player);

        // refreshOrRelock decides "nothing to do" from "an enchant that needs a first lock" itself,
        // so a fresh compass with no lock carrying an Intuition or Resonance enchant still reaches
        // it; this caller must not re-decide that upfront.
        forEachCompass(player, stack -> AmethystCompassItem.refreshOrRelock(stack, player.level(), player));
    }

    private static void forEachCompass(Player player, Consumer<ItemStack> action) {
        for (ItemStack stack : player.getInventory().items) {
            ifCompass(stack, action);
        }
        for (ItemStack stack : player.getInventory().offhand) {
            ifCompass(stack, action);
        }
    }

    private static void ifCompass(ItemStack stack, Consumer<ItemStack> action) {
        if (stack.getItem() instanceof AmethystCompassItem) {
            action.accept(stack);
        }
    }
}
