package com.arryn.frontiermode.difficulty.server;

import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.difficulty.ArmorSources;
import com.arryn.frontiermode.difficulty.Ladder;
import com.arryn.frontiermode.difficulty.RungOutcome;
import com.arryn.frontiermode.difficulty.common.ArmorMath;
import com.arryn.frontiermode.difficulty.common.ArmorSwitchSet;
import com.arryn.frontiermode.difficulty.common.DifficultyRules;
import com.arryn.frontiermode.difficulty.common.LadderMath;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.OptionalInt;

/**
 * What other modules call: the rungs of the stat ladder a Keeper, a Sentinel and a Feral are put on, the tests of who
 * is hostile and who is an ally, and the read of a player's armor. Those modules depend on Difficulty, never the
 * reverse.
 */
// see wiki frontiermode/architecture/difficulty § Module shape
public final class DifficultyAPI {

    private DifficultyAPI() {
    }

    /**
     * Whether {@code mob} is hostile as the ladder means it: a mob vanilla removes on Peaceful,
     * which is a {@code Monster} other than the Piglin, or a Ghast, a Phantom, a Slime or a Magma
     * Cube. The Warden is one (it is a {@code Monster}) and the Wither is left out.
     * {@code Mob#shouldDespawnInPeaceful} is protected, so the list is written out here.
     */
    // see wiki frontiermode/architecture/difficulty § Which mobs: vanilla's Peaceful rule
    public static boolean isLadderHostile(Mob mob) {
        if (mob instanceof WitherBoss) {
            return false;
        }
        if (mob instanceof Monster) {
            return !(mob instanceof Piglin);
        }
        // Slime also covers MagmaCube.
        return mob instanceof Ghast || mob instanceof Phantom || mob instanceof Slime;
    }

    /**
     * An ally: an iron golem (village-spawned or player-built) or a tamed wolf. Allies take the
     * ordinary growth, never attack a Keeper, and are what Sentinels attack first.
     */
    // see wiki frontiermode/architecture/difficulty § Allies,
    //     wiki frontiermode/architecture/boss,
    //     wiki frontiermode/architecture/sentinels/behavior § Defending the boss
    public static boolean isAlly(Entity entity) {
        return entity instanceof IronGolem || (entity instanceof Wolf wolf && wolf.isTame());
    }

    /**
     * Whether a mob takes the ally rung as it joins the level: an {@link #isAlly ally}, or any wolf, wild
     * or tame. Wider than {@code isAlly} on purpose: {@code isAlly} drives targeting, where a wild wolf
     * is not the player's ally. This way a wolf is on the ladder from the moment it exists, and taming
     * changes nothing about its rung.
     */
    // see wiki frontiermode/architecture/difficulty § Allies
    public static boolean isLadderAlly(Entity entity) {
        return isAlly(entity) || entity instanceof Wolf;
    }

    /**
     * Puts a Feral mob on the {@code feral} rung: {@code 1 + growth x (n - 1)} with {@code n} the path
     * tip's position, the same number the Nether uses ({@link #pathTipPosition}). A Feral is fresh in the
     * Wilds, where there is no Relevant Border and so no ordinary rung, and where it stands does not
     * matter. {@code n} is recorded as the rung's step, so the Info report shows the level. The outcome
     * says why nothing was written: {@link RungOutcome#ALREADY_RUNG} when a rung already had the mob, or
     * {@link RungOutcome#NO_PATH_TIP} when there is no path tip yet, in which case the mob stays vanilla.
     */
    // see wiki frontiermode/architecture/difficulty § The stat ladder
    public static RungOutcome applyFeralRung(Mob mob) {
        OptionalInt tip = pathTipPosition(mob.getServer());
        if (tip.isEmpty() || tip.getAsInt() < 1) {
            return RungOutcome.NO_PATH_TIP;
        }
        int n = tip.getAsInt();
        return Ladder.apply(mob, Ladder.RUNG_FERAL, n,
                LadderMath.multiplier(DifficultyRules.feralHealthGrowth(), n),
                LadderMath.multiplier(DifficultyRules.feralDamageGrowth(), n));
    }

    /**
     * The Overworld path tip's 1-based position: how far this world has come, and the {@code n} of the
     * Nether's ordinary rung and of the {@code feral} rung. The Overworld has the only path, so it is
     * one number for every player. Empty with no path or before the Overworld's Border facet is ready.
     */
    public static OptionalInt pathTipPosition(MinecraftServer server) {
        return BorderAPI.PATH(server.overworld())
                .map(path -> OptionalInt.of(path.size()))
                .orElseGet(OptionalInt::empty);
    }

    /**
     * {@code player}'s armor as one hidden number from 0 (bare skin) to 1 (the best vanilla kit), read from the armor
     * and toughness attributes and the Protection on the four armor slots. Nothing is stored and nothing is shown.
     */
    // see wiki frontiermode/architecture/difficulty § Armor answers back
    public static double armorCapability(Player player) {
        return ArmorSources.capabilityOf(player);
    }

    /**
     * Whether armor adjustment applies in {@code level}'s world. On unless the switch is found and off, so a
     * level with no server reads as on.
     */
    // see wiki frontiermode/architecture/difficulty § The armor adjustment switch
    public static boolean armorAdjustmentOn(Level level) {
        MinecraftServer server = level.getServer();
        return server == null || ArmorAdjustmentSwitch.isOn(server);
    }

    /** Turns armor adjustment on or off for this server session. */
    public static ArmorSwitchSet setArmorAdjustment(Level level, boolean on) {
        MinecraftServer server = level.getServer();
        return server == null ? ArmorSwitchSet.NOT_AVAILABLE : ArmorAdjustmentSwitch.set(server, on);
    }

    /**
     * What a use multiplies by for armor that beats what the thing being fought expects:
     * {@code counter ^ max(0, capability - expected)}, never below 1, and always 1 for a {@code counter} of 1. A
     * {@code counter} below 1 is a programming error.
     */
    public static double armorMultiplier(double counter, double capability, double expected) {
        return ArmorMath.multiplier(counter, capability, expected);
    }

    /** The mob's place on the stat ladder as one Info report line (level, rung, multipliers), if it has one. */
    public static java.util.Optional<String> describe(Mob mob) {
        return Ladder.describe(mob);
    }

    /** The Keeper's health growth: the ordinary growth plus the Keeper's. */
    // see wiki frontiermode/architecture/keeper/stats § Keeper stats: authored through 20, formula past it
    private static double keeperHealthGrowthTotal() {
        return DifficultyRules.ordinaryHealthGrowth() + DifficultyRules.keeperHealthGrowth();
    }

    /** The Keeper's damage growth: the ordinary growth plus the Keeper's. */
    private static double keeperDamageGrowthTotal() {
        return DifficultyRules.ordinaryDamageGrowth() + DifficultyRules.keeperDamageGrowth();
    }

    /**
     * A Keeper's health multiplier at {@code pathPosition} by the formula: 1 + the Keeper's total health growth x
     * (pathPosition - 1), so path position 1 is exactly vanilla.
     */
    public static double keeperHealthMultiplier(int pathPosition) {
        return LadderMath.multiplier(keeperHealthGrowthTotal(), pathPosition);
    }

    /** A Keeper's damage multiplier at {@code pathPosition} by the formula, as {@link #keeperHealthMultiplier}. */
    public static double keeperDamageMultiplier(int pathPosition) {
        return LadderMath.multiplier(keeperDamageGrowthTotal(), pathPosition);
    }

    /**
     * Puts {@code mob}, a Keeper that has not joined the level yet, on the Keeper rung with the
     * given multipliers, which the Keeper module works out from its stat tables.
     * {@link RungOutcome#ALREADY_RUNG} if a rung already had it.
     */
    // see wiki frontiermode/architecture/keeper/stats § Keeper stats: authored through 20, formula past it
    public static RungOutcome applyKeeperRung(Mob mob, int keeperPathPosition, double healthMultiplier,
                                          double damageMultiplier) {
        return Ladder.apply(mob, Ladder.RUNG_KEEPER, keeperPathPosition, healthMultiplier, damageMultiplier);
    }

    /**
     * Whether {@code mob} holds the Keeper rung, which a Keeper's body does from before it joins
     * the level.
     */
    // see wiki frontiermode/architecture/feral/spawning § The spawn decision
    public static boolean holdsKeeperRung(Mob mob) {
        return Ladder.RUNG_KEEPER.equals(Ladder.rungOf(mob));
    }

    /**
     * Puts {@code mob} on the Sentinel rung: {@code n} is its Keeper's path position, and the growth is the
     * ordinary growth plus a Sentinel share rising with {@code difficultyIntensity}, 1 beside the boss. Called
     * before the mob joins the level, so the ordinary rung never touches it. {@link RungOutcome#ALREADY_RUNG} if a
     * rung already had it.
     */
    // see wiki frontiermode/architecture/difficulty § One formula, a rung for each kind of mob
    public static RungOutcome applySentinelRung(Mob mob, int keeperPathPosition, double difficultyIntensity) {
        double healthGrowth = LadderMath.sentinelGrowth(DifficultyRules.ordinaryHealthGrowth(),
                DifficultyRules.sentinelHealthGrowthFar(), DifficultyRules.sentinelHealthGrowthNear(), difficultyIntensity);
        double damageGrowth = LadderMath.sentinelGrowth(DifficultyRules.ordinaryDamageGrowth(),
                DifficultyRules.sentinelDamageGrowthFar(), DifficultyRules.sentinelDamageGrowthNear(), difficultyIntensity);
        return Ladder.apply(mob, Ladder.RUNG_SENTINEL, keeperPathPosition,
                LadderMath.multiplier(healthGrowth, keeperPathPosition),
                LadderMath.multiplier(damageGrowth, keeperPathPosition));
    }
}
