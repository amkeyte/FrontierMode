package com.arryn.frontiermode.feral;

import com.arryn.frontiermode.core.DeathNameRequest;
import com.arryn.frontiermode.core.InfoRequest;
import com.arryn.frontiermode.difficulty.server.DifficultyAPI;
import com.arryn.frontiermode.sentinel.SentinelMarkers;
import com.arryn.satchel.common.ingress.GlobalConsumers;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Optional;

/**
 * The feral module's global consumers, written once for both lines: one for each of its own six events
 * ({@link HostileJoining}, {@link WildsPlacementCheck}, {@link WildsPositionCheck}, {@link FeralDrops},
 * {@link FeralExperience}, {@link FeralTakingDamage}), and two that answer a request of {@code core}'s: the Info
 * report's {@link InfoRequest}, with the Feral record a mob carries, and {@link DeathNameRequest}, with its name in a
 * death line. Each line's {@code FeralIngress} installs these.
 */
// see wiki frontiermode/architecture/feral/records § How Feral hooks the game
public final class FeralConsumers {

    private FeralConsumers() {
    }

    /** A fresh set of consumers: build one in the ingress's side-keyed factory. */
    public static GlobalConsumers declare() {
        GlobalConsumers declared = new GlobalConsumers();
        declared.listenForAll(HostileJoining.class, FeralTagging::onHostileJoining);
        declared.listenForAll(WildsPlacementCheck.class, FeralSpawnGateHandlers::onPlacementCheck);
        declared.listenForAll(WildsPositionCheck.class, FeralSpawnGateHandlers::onPositionCheck);
        declared.listenForAll(FeralDrops.class, FeralLootHandlers::onFeralDrops);
        declared.listenForAll(FeralExperience.class, FeralLootHandlers::onFeralExperience);
        declared.listenForAll(FeralTakingDamage.class, FeralArmor::onFeralTakingDamage);
        declared.listenForAll(InfoRequest.class, FeralConsumers::onInfo);
        declared.listenForAll(DeathNameRequest.class, FeralConsumers::onDeathName);
        return declared;
    }

    /**
     * A mob that carries the Feral record is a "Feral Zombie" in a death line. A Sentinel that joined in the Wilds
     * carries the record too, and answers as a Sentinel.
     */
    // see wiki frontiermode/architecture/core § Death lines
    private static void onDeathName(DeathNameRequest request) {
        if (FeralData.has(request.mob()) && !SentinelMarkers.isSentinel(request.mob())) {
            request.answer("frontiermode.death_name.feral");
        }
    }

    /** Registers the Feral answer; the work happens in the supplier, once per report. */
    private static void onInfo(InfoRequest request) {
        OUT.debug("[Feral] InfoRequest reached its consumer");

        for (Object subject : request.subjects()) {
            if (subject instanceof Mob mob) {
                request.add(subject, "feral", () -> feralLine(request.level(), mob, request.asker()));
            }
        }
    }

    /**
     * The distance the mob was tagged at, whether it is a pack member, its layer and the armor a hit by the asker would take, or null for a
     * mob with no record.
     */
    private static String feralLine(Level level, Mob mob, Optional<Player> asker) {
        return FeralData.read(mob)
                .map(facts -> "  Feral: distance " + facts.distance() + (facts.pack() ? ", pack member" : "")
                        + ", layer " + (facts.layer().isPresent() ? String.valueOf(facts.layer().getAsInt()) : "none")
                        + ", " + armorText(level, mob, asker))
                .orElse(null);
    }

    // The same words as the boss and Sentinel lines: "armor 0.62 x1.38", "(inert)" on Peaceful or while armor adjustment
    // is off, or "armor none" for a mob with no layer. Read for the asker as the hitter.
    private static String armorText(Level level, Mob mob, Optional<Player> asker) {
        boolean inert = level.getDifficulty() == Difficulty.PEACEFUL || !DifficultyAPI.armorAdjustmentOn(level);
        return FeralArmor.readFor(mob, asker.orElse(null))
                .map(reading -> reading.describe(inert))
                .orElse("armor none");
    }
}
