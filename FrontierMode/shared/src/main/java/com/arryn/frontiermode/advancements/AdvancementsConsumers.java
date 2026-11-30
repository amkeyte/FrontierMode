package com.arryn.frontiermode.advancements;

import com.arryn.frontiermode.core.FrontierLine;
import com.arryn.frontiermode.keeper.KeeperDefeated;
import com.arryn.frontiermode.keeper.KeeperHit;
import com.arryn.satchel.common.ingress.GlobalConsumers;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * The advancements module's global consumers, written once for both lines: the consumers of the Keeper's
 * {@link KeeperHit} and {@link KeeperDefeated} (advancements.md § How a grant runs). Vanilla keeps each player's
 * progress, so granting what a player already has does nothing and the module holds no state. There is no Peaceful
 * gate. Each line's {@code AdvancementsIngress} installs these.
 */
public final class AdvancementsConsumers {

    private AdvancementsConsumers() {
    }

    /** A fresh set of consumers: build one in the ingress's side-keyed factory. */
    public static GlobalConsumers declare() {
        GlobalConsumers declared = new GlobalConsumers();
        declared.listenForAll(KeeperHit.class, AdvancementsConsumers::onKeeperHit);
        declared.listenForAll(KeeperDefeated.class, AdvancementsConsumers::onKeeperDefeated);
        return declared;
    }

    /** A hit credited to a player: Something Isn't Right goes to that player. */
    private static void onKeeperHit(KeeperHit hit) {
        grant(hit.player(), AdvancementIds.SOMETHING_ISNT_RIGHT);
    }

    /**
     * A defeat: nothing without a credited player. Otherwise Something Isn't Right and then The Frontier Grows. The
     * first is granted here as well because a Keeper killed by its first hit may never post {@link KeeperHit}.
     */
    private static void onKeeperDefeated(KeeperDefeated defeated) {
        defeated.credited().ifPresent(player -> {
            grant(player, AdvancementIds.SOMETHING_ISNT_RIGHT);
            grant(player, AdvancementIds.THE_FRONTIER_GROWS);
        });
    }

    private static void grant(Player player, ResourceLocation advancement) {
        OUT.debug("[Advancements] granting " + advancement + " to " + player.getScoreboardName());
        FrontierLine.awardAdvancement(player, advancement, AdvancementIds.GRANTED);
    }
}
