package com.arryn.frontiermode.sentinel;

import com.arryn.frontiermode.boss.ArmorReading;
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

/**
 * The Sentinel module's global consumers (wiki/frontiermode/architecture/sentinels.md § Class map), written once for
 * both lines: the three consumers of the Keeper's events ({@link KeeperCreated}, {@link KeeperHit},
 * {@link KeeperDefeated}; keeper.md § Keeper events), the consumer of the Info report's {@link InfoRequest}, which adds
 * the {@code sentinel:} line, {@link SentinelTakingDamage}'s one consumer, which takes a Sentinel's own armor reading and
 * lets each hit land at one over it, and one consumer for each of the four events the Sentinel handlers hear:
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
        declared.listenForAll(SentinelTakingDamage.class, SentinelConsumers::onSentinelTakingDamage);
        declared.listenForAll(SentinelJoining.class, SentinelJigHandlers::onSentinelJoining);
        declared.listenForAll(SentinelPlacementCheck.class, SentinelJigHandlers::onSpawnPlacementCheck);
        declared.listenForAll(SentinelPositionCheck.class, SentinelJigHandlers::onSpawnPositionCheck);
        declared.listenForAll(SentinelConverting.class, SentinelJigHandlers::onSentinelConverting);
        return declared;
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
     * adjustment is off, nothing: no reading, and the hit lands as it is. Otherwise a Sentinel with no reading takes
     * one at its first hit by a player, against its Keeper's rule, and keeps it for its life; a held reading divides
     * every hit, whatever dealt it. With no Keeper record for its boss id there is no reading.
     */
    private static void onSentinelTakingDamage(SentinelTakingDamage hit) {
        Level level = hit.level();
        if (level.getDifficulty() == Difficulty.PEACEFUL || !DifficultyAPI.armorAdjustmentOn(level)) {
            return;
        }
        Mob sentinel = hit.sentinel();
        Optional<ArmorReading> reading = SentinelData.readArmorReading(sentinel);
        if (reading.isEmpty() && hit.source().getEntity() instanceof Player hitter) {
            reading = KeeperAPI.armorReadingFor(level, hit.bossId(), sentinel, hitter);
            reading.ifPresent(taken -> {
                SentinelData.writeArmorReading(sentinel, taken);
                OUT.debug("[Sentinel] armor read capability=" + taken.capability() + " multiplier="
                        + taken.multiplier());
            });
        }
        reading.ifPresent(held -> {
            if (held.multiplier() > 1.0) {
                hit.setAmount((float) (hit.amount() / held.multiplier()));
                OUT.debug(String.format("[Sentinel] hit scaled x1/%.2f", held.multiplier()));
            }
        });
    }

    /** Registers the Sentinel answer; the work happens in the supplier, once per report. */
    private static void onInfo(InfoRequest request) {
        OUT.debug("[Sentinel] InfoRequest reached its consumer");

        for (Object subject : request.subjects()) {
            if (subject instanceof Mob mob) {
                request.add(subject, "sentinel", () -> sentinelLine(request.level(), mob));
            }
        }
    }

    /** The Sentinel line, or null for a mob that carries no Sentinel record. */
    private static String sentinelLine(Level level, Mob mob) {
        return SentinelData.read(mob)
                .map(facts -> String.format("  Sentinel: scale %.2f, boss #%s, %s", facts.scale(),
                        Ids.shortId(facts.bossId()), armorText(level, mob)))
                .orElse(null);
    }

    // The same words as the boss line: "armor 0.62 x1.38", "(inert)" while armor adjustment is off, or "armor none".
    private static String armorText(Level level, Mob mob) {
        return SentinelData.readArmorReading(mob)
                .map(reading -> String.format("armor %.2f x%.2f%s", reading.capability(), reading.multiplier(),
                        DifficultyAPI.armorAdjustmentOn(level) ? "" : " (inert)"))
                .orElse("armor none");
    }
}
