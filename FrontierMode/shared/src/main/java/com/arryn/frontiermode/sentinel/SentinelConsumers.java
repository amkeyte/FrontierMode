package com.arryn.frontiermode.sentinel;

import com.arryn.frontiermode.core.DeathNameRequest;
import com.arryn.frontiermode.core.InfoRequest;
import com.arryn.frontiermode.difficulty.server.DifficultyAPI;
import com.arryn.frontiermode.keeper.KeeperAPI;
import com.arryn.frontiermode.keeper.KeeperCreated;
import com.arryn.frontiermode.keeper.KeeperDefeated;
import com.arryn.frontiermode.keeper.KeeperHit;
import com.arryn.frontiermode.sentinel.server.SentinelPresence;
import com.arryn.satchel.common.ingress.GlobalConsumers;
import com.arryn.satchel.common.util.Ids;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.UUID;

/**
 * The Sentinel module's global consumers (wiki/frontiermode/architecture/sentinels.md § Class map), written once for
 * both lines: the three consumers of the Keeper's events ({@link KeeperCreated}, {@link KeeperHit},
 * {@link KeeperDefeated}; keeper.md § Keeper events), the consumer of the Info report's {@link InfoRequest}, which adds
 * the {@code sentinel:} line, {@link SentinelTakingDamage}'s one consumer, which reads the Sentinel's armor at each hit and
 * lets it land at one over the multiplier, and one consumer for each of the four events the Sentinel handlers hear:
 * {@link SentinelJoining}, {@link SentinelPlacementCheck}, {@link SentinelPositionCheck} and
 * {@link SentinelConverting}. Each line's {@code SentinelIngress} installs these.
 */
public final class SentinelConsumers {

    private SentinelConsumers() {
    }

    /** A fresh set of consumers: build one in the ingress's side-keyed factory. */
    public static GlobalConsumers declare() {
        GlobalConsumers declared = new GlobalConsumers();
        declared.listenForAll(KeeperCreated.class, SentinelConsumers::onKeeperCreated);
        declared.listenForAll(KeeperHit.class, SentinelConsumers::onKeeperHit);
        declared.listenForAll(KeeperDefeated.class, SentinelConsumers::onKeeperDefeated);
        declared.listenForAll(InfoRequest.class, SentinelConsumers::onInfo);
        declared.listenForAll(DeathNameRequest.class, SentinelConsumers::onDeathName);
        declared.listenForAll(SentinelTakingDamage.class, SentinelConsumers::onSentinelTakingDamage);
        declared.listenForAll(SentinelJoining.class, SentinelJigHandlers::onSentinelJoining);
        declared.listenForAll(SentinelPlacementCheck.class, SentinelJigHandlers::onSpawnPlacementCheck);
        declared.listenForAll(SentinelPositionCheck.class, SentinelJigHandlers::onSpawnPositionCheck);
        declared.listenForAll(SentinelConverting.class, SentinelJigHandlers::onSentinelConverting);
        return declared;
    }

    /** A mob that carries the Sentinel record is a "Sentinel Zombie" in a death line (core.md § Death lines). */
    private static void onDeathName(DeathNameRequest request) {
        if (SentinelData.has(request.mob())) {
            request.answer("frontiermode.death_name.sentinel");
        }
    }

    /**
     * A Keeper was created for a Border (keeper.md § Keeper events): the Border gets its two Sentinel curves if it
     * lacks them. Idempotent, so a restart or a second creation is a no-op.
     */
    private static void onKeeperCreated(KeeperCreated created) {
        OUT.debug("[Sentinel] KeeperCreated reached its consumer");
        SentinelConversion.ensureSentinelCurves(created.level(), created.borderId());
    }

    /**
     * A player hit a Keeper (keeper.md § Keeper events), once per new credited hit: that Keeper's Sentinels near the
     * fight turn on the player (sentinels.md § Defending the boss).
     */
    private static void onKeeperHit(KeeperHit hit) {
        OUT.debug("[Sentinel] KeeperHit reached its consumer");
        Level level = hit.level();
        SentinelPresence.of(level).ifPresent(
                presence -> presence.alertSentinelsOf(level, hit.bossId(), hit.mob(), hit.player()));
    }

    /**
     * A Keeper was defeated, a real defeat only (keeper.md § Keeper events): its present Sentinels are queued for the
     * staggered kill, credited to the player who defeated it, or uncredited for a forced defeat (sentinels.md § When
     * the boss is defeated).
     */
    private static void onKeeperDefeated(KeeperDefeated defeated) {
        OUT.debug("[Sentinel] KeeperDefeated reached its consumer");
        SentinelPresence.of(defeated.level()).ifPresent(presence -> presence.doomSentinelsOf(
                defeated.bossId(), defeated.credited().map(Player::getUUID).orElse(null)));
    }

    /**
     * A Sentinel is about to take damage (sentinels.md § Sentinels answer armor too). On Peaceful, or while armor
     * adjustment is off, nothing: the hit lands as it is. So it does when the causing entity is not a player. Otherwise
     * its Keeper's rule is read at this hit, for that player alone, and the amount is divided by the multiplier.
     * Nothing is kept. With no Keeper record for its boss id the hit lands as it is.
     */
    private static void onSentinelTakingDamage(SentinelTakingDamage hit) {
        Level level = hit.level();
        if (level.getDifficulty() == Difficulty.PEACEFUL || !DifficultyAPI.armorAdjustmentOn(level)) {
            return;
        }
        if (!(hit.source().getEntity() instanceof Player hitter)) {
            return;
        }
        KeeperAPI.armorReadingFor(level, hit.bossId(), hitter).ifPresent(reading -> {
            if (reading.multiplier() > 1.0) {
                hit.setAmount((float) (hit.amount() / reading.multiplier()));
                OUT.debug("[Sentinel] hit scaled capability=" + reading.capability() + " multiplier="
                        + reading.multiplier());
            }
        });
    }

    /** Registers the Sentinel answer; the work happens in the supplier, once per report. */
    private static void onInfo(InfoRequest request) {
        OUT.debug("[Sentinel] InfoRequest reached its consumer");

        for (Object subject : request.subjects()) {
            if (subject instanceof Mob mob) {
                request.add(subject, "sentinel", () -> sentinelLine(request.level(), mob, request.asker()));
            }
        }
    }

    /** The Sentinel line, or null for a mob that carries no Sentinel record. */
    private static String sentinelLine(Level level, Mob mob, Optional<Player> asker) {
        return SentinelData.read(mob)
                .map(facts -> String.format("  Sentinel: scale %.2f, boss #%s, %s", facts.scale(),
                        Ids.shortId(facts.bossId()), armorText(level, facts.bossId(), mob, asker)))
                .orElse(null);
    }

    // The same words as the boss line: "armor 0.62 x1.38", "(inert)" on Peaceful or while armor adjustment is off, or
    // "armor none" with no Keeper record. Read for the asker as the hitter.
    private static String armorText(Level level, UUID bossId, Mob mob, Optional<Player> asker) {
        boolean inert = level.getDifficulty() == Difficulty.PEACEFUL || !DifficultyAPI.armorAdjustmentOn(level);
        return KeeperAPI.armorReadingFor(level, bossId, asker.orElse(null))
                .map(reading -> reading.describe(inert))
                .orElse("armor none");
    }
}
