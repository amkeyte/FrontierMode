package com.arryn.frontiermode.difficulty.server;

import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.core.server.ServerTasks;
import com.arryn.frontiermode.difficulty.DifficultyIngress;
import com.arryn.frontiermode.difficulty.Ladder;
import com.arryn.frontiermode.difficulty.LadderHit;
import com.arryn.frontiermode.difficulty.MobJoining;
import com.arryn.frontiermode.difficulty.RungOutcome;
import com.arryn.frontiermode.difficulty.WolfTaming;
import com.arryn.frontiermode.difficulty.common.DifficultyRules;
import com.arryn.frontiermode.difficulty.common.LadderMath;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.level.Level;

import java.util.OptionalInt;

/**
 * The ladder's three consumers: the rung as a mob joins the level, damage scaling as a hit lands, and
 * the heal and rung fallback as a wolf is tamed. {@link DifficultyIngress}'s resolvers have already
 * dropped what is not a fresh join, a scaled hit or a wolf.
 */
// see wiki frontiermode/architecture/difficulty § Module shape
public final class DifficultyHandlers {

    private DifficultyHandlers() {
    }

    /**
     * Puts a mob that has just appeared on its rung, if no rung has reached it yet. A ladder hostile takes the ordinary
     * rung, and an iron golem or any wolf ({@link DifficultyAPI#isLadderAlly}) the ally rung, each if the ambient
     * Difficulty at its own position is 2 or more. In the Nether a hostile reads the Overworld's path tip in place of
     * that. A vex summoned by an Evoker Keeper takes the summon's own values.
     *
     * <p>A reloaded mob already has its values and never comes here. Joining the level is the moment, not
     * spawn-finalize, because it also catches spawners, reinforcements, raids and slime splits.
     */
    // see wiki frontiermode/architecture/difficulty § When it's set: once, as the mob joins the level, § The Nether
    public static void onMobJoining(MobJoining joining) {
        Mob mob = joining.mob();
        if (!(joining.level() instanceof ServerLevel level) || Ladder.claimed(mob)) {
            return;
        }

        // A vex an Evoker Keeper summoned: the Keeper-summon values, before the ordinary rung can
        // reach it. Vanilla sets a summoned vex's owner before adding it to the level.
        if (mob instanceof Vex vex && vex.getOwner() != null
                && Ladder.RUNG_KEEPER.equals(Ladder.rungOf(vex.getOwner()))) {
            if (Ladder.apply(vex, Ladder.RUNG_KEEPER_SUMMON, 0, 1.0,
                    DifficultyRules.keeperVexDamage() / DifficultyRules.vexReferenceHit()) == RungOutcome.APPLIED) {
                OUT.debug("[Difficulty] " + Ladder.RUNG_KEEPER_SUMMON + " rung on " + vex.getType() + " at " + vex.blockPosition());
            }
            return;
        }

        String rung = DifficultyAPI.isLadderAlly(mob) ? Ladder.RUNG_ALLY
                : DifficultyAPI.isLadderHostile(mob) || isNetherPiglinKin(level, mob) ? Ladder.RUNG_ORDINARY : null;
        if (rung != null) {
            applyAmbientRung(level, mob, rung);
        }
    }

    /**
     * Heals a wolf to its real maximum health as it is tamed, and puts it on the ally rung if it has none: one that
     * spawned where there is no Relevant Border and is tamed on claimed ground. Any other wolf has had its rung since
     * it joined the level. The event fires just before the tame applies.
     */
    // see wiki frontiermode/architecture/difficulty § Allies
    public static void onWolfTaming(WolfTaming taming) {
        Wolf wolf = taming.wolf();
        if (!(wolf.level() instanceof ServerLevel level)) {
            return;
        }
        if (!Ladder.claimed(wolf)) {
            applyAmbientRung(level, wolf, Ladder.RUNG_ALLY);
        }

        // Taming is still to come: vanilla then sets the wolf's base health and its health to 20, which
        // would leave a scaled wolf at 20 of a higher maximum -- claimed or not. One tick on, with the
        // tame done, heal it to its real maximum.
        ServerTasks.nextTick(level, () -> {
            if (wolf.isAlive() && wolf.isTame()) {
                wolf.setHealth(wolf.getMaxHealth());
                OUT.debug("[Difficulty] tamed wolf healed to " + wolf.getMaxHealth() + " at " + wolf.blockPosition());
            }
        });
    }

    /**
     * The ordinary growth at the mob's own position: the ambient Difficulty there, if it is 2 or more.
     * Ordinary hostiles and allies share the numbers and differ only in the rung they record.
     */
    private static void applyAmbientRung(ServerLevel level, Mob mob, String rung) {
        OptionalInt difficulty = Ladder.RUNG_ORDINARY.equals(rung) && level.dimension() == Level.NETHER
                ? netherDifficulty(level)
                : ambientDifficulty(level, mob.blockPosition());
        if (difficulty.isEmpty() || difficulty.getAsInt() < 2) {
            return;
        }

        int n = difficulty.getAsInt();
        Ladder.apply(mob, rung, n,
                LadderMath.multiplier(DifficultyRules.ordinaryHealthGrowth(), n),
                LadderMath.multiplier(DifficultyRules.ordinaryDamageGrowth(), n));
    }

    /**
     * Damage isn't a stat: it is scaled here, as it lands, by the multiplier on whatever dealt it,
     * for melee, arrows, blasts and fangs alike. The event fires before armor, so armor still
     * reduces a scaled hit. The resolver passes only a hit whose attacker's record holds the
     * multiplier.
     */
    // see wiki frontiermode/architecture/difficulty § Damage scales when it lands
    public static void onLadderHit(LadderHit hit) {
        double multiplier = hit.multiplier();
        hit.setAmount((float) (hit.amount() * multiplier));
    }

    /**
     * All Nether mobs scale, so in the Nether the Piglin and the Hoglin join the ladder
     * hostiles. {@link DifficultyAPI#isLadderHostile} leaves both out (the Piglin is a barterer, the
     * Hoglin an {@code Animal}), and everywhere else they stay vanilla.
     */
    private static boolean isNetherPiglinKin(Level level, Mob mob) {
        return level.dimension() == Level.NETHER && (mob instanceof Piglin || mob instanceof Hoglin);
    }

    /**
     * The Nether has no Borders and so no ground to read: its hostiles take the Overworld path
     * tip's 1-based position as {@code n}. Empty with no path or before the Overworld's Border
     * facet is ready, so the mob stays vanilla.
     */
    // see wiki frontiermode/architecture/difficulty § The Nether
    private static OptionalInt netherDifficulty(ServerLevel nether) {
        return DifficultyAPI.pathTipPosition(nether.getServer());
    }

    /** The ambient Difficulty at {@code pos}; empty with no Relevant Border or before Border is ready. */
    private static OptionalInt ambientDifficulty(Level level, BlockPos pos) {
        return BorderAPI.ambientDifficultyAt(level, pos);
    }
}
