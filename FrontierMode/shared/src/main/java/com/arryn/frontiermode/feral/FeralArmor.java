package com.arryn.frontiermode.feral;

import com.arryn.frontiermode.boss.ArmorReading;
import com.arryn.frontiermode.difficulty.server.DifficultyAPI;
import com.arryn.frontiermode.feral.common.FeralRules;
import com.arryn.frontiermode.keeper.KeeperAPI;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.OptionalInt;

/**
 * Feral answer armor (feral.md § Feral answer armor): a Feral mob reads armor at its own first hit by a player,
 * against what the layer it was tagged in expects, and keeps that reading for its life; a held reading divides every
 * hit, whatever dealt it. On Peaceful, or while armor adjustment is off, nothing is read and the hit lands as it is. A
 * mob tagged with no path tip has no layer and reads nothing. Hears {@link FeralTakingDamage}.
 */
final class FeralArmor {

    private FeralArmor() {
    }

    static void onFeralTakingDamage(FeralTakingDamage hit) {
        Level level = hit.level();
        if (level.getDifficulty() == Difficulty.PEACEFUL || !DifficultyAPI.armorAdjustmentOn(level)) {
            return;
        }
        Mob mob = hit.mob();
        Optional<ArmorReading> reading = FeralData.readArmorReading(mob);
        if (reading.isEmpty() && hit.source().getEntity() instanceof Player hitter) {
            reading = read(mob, hitter);
        }
        reading.ifPresent(held -> {
            if (held.multiplier() > 1.0) {
                hit.setAmount((float) (hit.amount() / held.multiplier()));
                OUT.debug(String.format("[Feral] hit scaled x1/%.2f", held.multiplier()));
            }
        });
    }

    // Takes the reading and saves it on the mob; empty for a mob whose record carries no layer.
    private static Optional<ArmorReading> read(Mob mob, Player hitter) {
        OptionalInt layer = FeralData.read(mob).map(FeralData.Facts::layer).orElse(OptionalInt.empty());
        if (layer.isEmpty()) {
            return Optional.empty();
        }
        double capability = DifficultyAPI.fightCapability(mob, FeralRules.feralArmorRange(), hitter);
        double expected = KeeperAPI.expectedCapability(layer.getAsInt());
        ArmorReading reading = new ArmorReading(capability,
                DifficultyAPI.armorMultiplier(FeralRules.feralArmorCounter(), capability, expected));
        FeralData.writeArmorReading(mob, reading);
        OUT.debug("[Feral] armor read layer=" + layer.getAsInt() + " capability=" + reading.capability()
                + " multiplier=" + reading.multiplier());
        return Optional.of(reading);
    }
}
