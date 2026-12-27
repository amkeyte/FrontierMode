package com.arryn.frontiermode.advancements;

import com.arryn.frontiermode.advancements.common.AdvancementLogic;
import com.arryn.frontiermode.border.WildsEntered;
import com.arryn.frontiermode.boss.BossAPI;
import com.arryn.frontiermode.core.FrontierIds;
import com.arryn.frontiermode.core.FrontierLine;
import com.arryn.frontiermode.core.server.ServerTasks;
import com.arryn.frontiermode.keeper.KeeperAPI;
import com.arryn.frontiermode.keeper.KeeperDefeated;
import com.arryn.frontiermode.keeper.KeeperHit;
import com.arryn.frontiermode.keeper.common.fixture.KeeperRecord;
import com.arryn.satchel.common.ingress.GlobalConsumers;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.UUID;

/**
 * The advancements module's global consumers, written once for both lines: the consumers of the Keeper's
 * {@link KeeperHit} and {@link KeeperDefeated}, Border's {@link WildsEntered} and the module's own
 * {@link PlayerHurtByMob}. Vanilla keeps each player's progress, so granting what a player already has does
 * nothing and the module holds no state. Peaceful has no gate of its own: the two advancements it rules out carry
 * that in their own rules. Each line's {@code AdvancementsIngress} installs these.
 */
// see wiki frontiermode/architecture/advancements § How a grant runs
public final class AdvancementsConsumers {

    /** The effect Gooey Goodbye asks about; no such effect exists on a line before 1.21. */
    private static final ResourceLocation OOZING = FrontierIds.of("minecraft", "oozing");

    private AdvancementsConsumers() {
    }

    /** A fresh set of consumers: build one in the ingress's side-keyed factory. */
    public static GlobalConsumers declare() {
        GlobalConsumers declared = new GlobalConsumers();
        declared.listenForAll(KeeperHit.class, AdvancementsConsumers::onKeeperHit);
        declared.listenForAll(KeeperDefeated.class, AdvancementsConsumers::onKeeperDefeated);
        declared.listenForAll(WildsEntered.class, AdvancementsConsumers::onWildsEntered);
        declared.listenForAll(PlayerHurtByMob.class, AdvancementsConsumers::onPlayerHurtByMob);
        return declared;
    }

    /** A hit credited to a player: Finders Keepers goes to that player. */
    private static void onKeeperHit(KeeperHit hit) {
        grant(hit.player(), AdvancementIds.FINDERS_KEEPERS);
    }

    /** A defeat: each earner is granted, and a forced defeat has none. */
    private static void onKeeperDefeated(KeeperDefeated defeated) {
        defeated.earners().forEach(player -> grantForDefeat(player, defeated));
    }

    /**
     * Everything an earner gets by this Keeper. Finders Keepers is among them because a Keeper
     * killed by its first hit may never post {@link KeeperHit}, and an earner of a pad finish may never have hit it.
     */
    private static void grantForDefeat(Player player, KeeperDefeated defeated) {
        Level level = defeated.level();
        // The base marks the record defeated before it posts, so the record is there.
        KeeperRecord record = keeperRecord(level, defeated.bossId()).orElseThrow(() -> new IllegalStateException(
                "No Keeper record for the defeated boss " + defeated.bossId()));
        boolean oozing = defeated.body().map(body -> FrontierLine.hasEffect(body, OOZING)).orElse(false);

        for (String path : AdvancementLogic.forDefeat(KeeperAPI.pathPositionOf(record), record.body(), oozing,
                peaceful(level))) {
            grant(player, FrontierIds.of(path));
        }
        // The criterion is the body's name; a name the file does not list grants nothing.
        grant(player, AdvancementIds.KEEPERS_HUNTED, record.body());
    }

    private static void onWildsEntered(WildsEntered entered) {
        grant(entered.player(), AdvancementIds.RULE_3);
    }

    /** A deep Keeper's hit: I Will Survive! goes to the player if they are still alive at the end of the tick. */
    private static void onPlayerHurtByMob(PlayerHurtByMob hurt) {
        Player player = hurt.player();
        Level level = player.level();
        Optional<KeeperRecord> keeper = BossAPI.roster(level)
                .flatMap(roster -> roster.bossFor(hurt.attacker().getUUID()))
                .flatMap(boss -> keeperRecord(level, boss.bossId()));

        if (keeper.isPresent()
                && AdvancementLogic.deepHit(KeeperAPI.pathPositionOf(keeper.get()), peaceful(level))) {
            // The damage event comes before vanilla decides whether the hit kills or a totem saves.
            ServerTasks.nextTick(level, () -> {
                if (player.isAlive()) {
                    grant(player, AdvancementIds.I_WILL_SURVIVE);
                }
            });
        }
    }

    private static Optional<KeeperRecord> keeperRecord(Level level, UUID bossId) {
        return KeeperAPI.keepers(level).flatMap(keepers -> keepers.get(bossId));
    }

    private static boolean peaceful(Level level) {
        return level.getDifficulty() == Difficulty.PEACEFUL;
    }

    private static void grant(Player player, ResourceLocation advancement) {
        grant(player, advancement, AdvancementIds.GRANTED);
    }

    private static void grant(Player player, ResourceLocation advancement, String criterion) {
        OUT.debug("[Advancements] granting " + advancement + " (" + criterion + ") to " + player.getScoreboardName());
        FrontierLine.awardAdvancement(player, advancement, criterion);
    }
}
