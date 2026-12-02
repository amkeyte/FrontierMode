package com.arryn.frontiermode.boss;

import com.arryn.satchel.common.jig.guts.ScopeInfo;
import com.arryn.satchel.common.jig.mob.MobScope;
import com.arryn.satchel.common.trinket.Trinket;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * A boss that players meet better armored than it expects is tougher (wiki/frontiermode/architecture/boss.md § The
 * ArmorAnswer ability): its health is multiplied by {@code m}, which the boss does by letting each hit land at
 * {@code 1/m} of its amount. Nothing is set on the body. The ability is the mechanism; the kind passes the numbers: an
 * {@code on} check, whether armor adjustment is on in a level, a {@code range} in blocks, and a {@code rule} from the
 * players in the fight to an {@link ArmorReading}.
 *
 * <p>It hears {@link BossTakingDamage}, where the amount is after armor and can still be changed. At every hit: on
 * Peaceful, or while the {@code on} check answers false, nothing. Otherwise the rule runs over the players in the fight,
 * every player within {@code range} of the body, spectators left out, and the hit's causing player wherever they are,
 * and the amount is divided by that reading's multiplier. A hit with no player behind it and none in range is the
 * authored fight. Nothing is kept between hits, so armor put on mid-fight counts from the next hit and armor taken off
 * stops counting.
 *
 * <p>It also hands the {@link Boss} a way to read the armor for an Info asker, as it hands over the {@code on} check
 * for the Boss's own use.
 *
 * <p>Server only: the kind subscribes it under {@code Satchel.isServer()}. It keeps no state of its own.
 */
public final class ArmorAnswer implements Trinket {

    private final Boss boss;
    private final Predicate<Level> on;
    private final double range;
    private final Function<List<Player>, ArmorReading> rule;

    public ArmorAnswer(Boss boss, Predicate<Level> on, double range, Function<List<Player>, ArmorReading> rule) {
        this.boss = Objects.requireNonNull(boss, "boss");
        this.on = Objects.requireNonNull(on, "on");
        this.range = range;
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
        Player hitter = event.source().getEntity() instanceof Player player ? player : null;
        ArmorReading reading = readFor(level, body, hitter);
        if (reading.multiplier() > 1.0) {
            event.setAmount((float) (event.amount() / reading.multiplier()));
            OUT.debug("[Boss] armor read capability=" + reading.capability() + " multiplier="
                    + reading.multiplier());
        }
    }

    // The Info text for what a hit by the asker would take now; the authored fight with no asker and no one in range.
    private String describe(Mob body, Player asker) {
        Level level = body.level();
        return readFor(level, body, asker).describe(inert(level));
    }

    private boolean inert(Level level) {
        return level.getDifficulty() == Difficulty.PEACEFUL || !on.test(level);
    }

    // The rule over the players in the fight; the authored fight when there are none.
    private ArmorReading readFor(Level level, Mob body, Player hitter) {
        List<Player> players = playersInFight(level, body, hitter);
        if (players.isEmpty()) {
            return ArmorReading.BASE;
        }
        ArmorReading reading = rule.apply(players);
        if (!(reading.multiplier() >= 1.0)) {
            throw new IllegalStateException("[Boss] ArmorAnswer: the rule answered a multiplier below 1 ("
                    + reading.multiplier() + ") for bossId=" + boss.bossId());
        }
        return reading;
    }

    // Every player within range of the body, spectators left out, and the hitting player whatever their distance, so
    // a bow shot from beyond the range still counts.
    private List<Player> playersInFight(Level level, Mob body, Player hitter) {
        double rangeSqr = range * range;
        List<Player> players = new ArrayList<>();
        for (Player player : level.players()) {
            if (!player.isSpectator() && player.distanceToSqr(body) <= rangeSqr) {
                players.add(player);
            }
        }
        if (hitter != null && !players.contains(hitter)) {
            players.add(hitter);
        }
        return players;
    }
}
