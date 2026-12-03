package com.arryn.frontiermode.boss;

import com.arryn.satchel.common.jig.guts.ScopeInfo;
import com.arryn.satchel.common.jig.mob.MobScope;
import com.arryn.satchel.common.trinket.Trinket;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * A boss that players meet better armored than it expects is tougher (wiki/frontiermode/architecture/boss.md § The
 * ArmorAnswer ability): its health is multiplied by {@code m}, which the boss does by letting each hit land at
 * {@code 1/m} of its amount. Nothing is set on the body. The ability is the mechanism; the kind passes the numbers: an
 * {@code on} check, whether armor adjustment is on in a level, and a {@code rule} from one player to an
 * {@link ArmorReading}.
 *
 * <p>It hears {@link BossTakingDamage}, where the amount is after armor and can still be changed. At every hit: on
 * Peaceful, or while the {@code on} check answers false, nothing. Otherwise the rule runs over the hit's causing
 * player alone, wherever they are, and the amount is divided by that reading's multiplier. Nobody else counts, and a
 * hit with no player behind it lands as authored. Nothing is kept between hits, so armor put on mid-fight counts from
 * the next hit and armor taken off stops counting.
 *
 * <p>It also hands the {@link Boss} a way to read the armor for an Info asker, as it hands over the {@code on} check
 * for the Boss's own use.
 *
 * <p>Server only: the kind subscribes it under {@code Satchel.isServer()}. It keeps no state of its own.
 */
public final class ArmorAnswer implements Trinket {

    private final Boss boss;
    private final Predicate<Level> on;
    private final Function<Player, ArmorReading> rule;

    public ArmorAnswer(Boss boss, Predicate<Level> on, Function<Player, ArmorReading> rule) {
        this.boss = Objects.requireNonNull(boss, "boss");
        this.on = Objects.requireNonNull(on, "on");
        this.rule = Objects.requireNonNull(rule, "rule");
    }

    @Override
    public void onAttach(ScopeInfo info) {
        MobScope scope = info.scopeAs();
        Mob body = scope.mob();
        boss.setArmorDescriber(asker -> describe(body, asker.orElse(null)));
        info.listenFor(BossTakingDamage.class, event -> onTakingDamage(event, body));
    }

    private void onTakingDamage(BossTakingDamage event, Mob body) {
        Level level = body.level();
        if (inert(level)) {
            return;
        }
        if (!(event.source().getEntity() instanceof Player hitter)) {
            return;
        }
        ArmorReading reading = readFor(hitter);
        if (reading.multiplier() > 1.0) {
            event.setAmount((float) (event.amount() / reading.multiplier()));
            OUT.debug("[Boss] armor read capability=" + reading.capability() + " multiplier="
                    + reading.multiplier());
        }
    }

    // The Info text for what a hit by the asker would take now; the authored fight with no asker.
    private String describe(Mob body, Player asker) {
        return readFor(asker).describe(inert(body.level()));
    }

    private boolean inert(Level level) {
        return level.getDifficulty() == Difficulty.PEACEFUL || !on.test(level);
    }

    // The rule over the hitting player; the authored fight when there is none.
    private ArmorReading readFor(Player hitter) {
        if (hitter == null) {
            return ArmorReading.BASE;
        }
        ArmorReading reading = rule.apply(hitter);
        if (!(reading.multiplier() >= 1.0)) {
            throw new IllegalStateException("[Boss] ArmorAnswer: the rule answered a multiplier below 1 ("
                    + reading.multiplier() + ") for bossId=" + boss.bossId());
        }
        return reading;
    }
}
