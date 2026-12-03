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
 * Feral answer armor (feral.md § Feral answer armor): a Feral mob reads armor at every hit, against what the layer it
 * was tagged in expects, and divides the hit by the multiplier. Nothing is kept between hits. On Peaceful, or while
 * armor adjustment is off, nothing is read and the hit lands as it is. A mob tagged with no path tip has no layer and
 * reads nothing. Hears {@link FeralTakingDamage}.
 */
final class FeralArmor {

    private FeralArmor() {
    }

    static void onFeralTakingDamage(FeralTakingDamage hit) {
        Level level = hit.level();
        if (level.getDifficulty() == Difficulty.PEACEFUL || !DifficultyAPI.armorAdjustmentOn(level)) {
            return;
        }
        if (!(hit.source().getEntity() instanceof Player hitter)) {
            return;
        }
        readFor(hit.mob(), hitter).ifPresent(reading -> {
            if (reading.multiplier() > 1.0) {
                hit.setAmount((float) (hit.amount() / reading.multiplier()));
                OUT.debug("[Feral] hit scaled capability=" + reading.capability() + " multiplier="
                        + reading.multiplier());
            }
        });
    }

    /**
     * The reading a hit by {@code hitter} (null for none, which answers {@link ArmorReading#BASE}) would take on
     * {@code mob} now: the hitter's capability against its layer's expected one. Empty for a mob whose record carries
     * no layer.
     */
    static Optional<ArmorReading> readFor(Mob mob, Player hitter) {
        OptionalInt layer = FeralData.read(mob).map(FeralData.Facts::layer).orElse(OptionalInt.empty());
        if (layer.isEmpty()) {
            return Optional.empty();
        }
        double capability = hitter == null ? 0.0 : DifficultyAPI.armorCapability(hitter);
        double expected = KeeperAPI.expectedCapability(layer.getAsInt());
        return Optional.of(new ArmorReading(capability,
                DifficultyAPI.armorMultiplier(FeralRules.feralArmorCounter(), capability, expected)));
    }
}
