package com.arryn.frontiermode.feral.server;

import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.feral.FeralTagging;
import com.arryn.frontiermode.feral.common.FeralLogic;
import com.arryn.frontiermode.core.server.MobSpawns;
import com.arryn.frontiermode.feral.common.FeralRules;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;

/**
 * The density companion: an extra hostile of the same type beside one that has just spawned, more of them the farther
 * out. Built and switched off, in favor of the pack ({@link FeralPackSpawner}). A helper keeps no field; it takes the
 * mob and the level as arguments.
 */
// see wiki frontiermode/architecture/feral/spawning § The spawn decision
final class FeralDensity {

    // Switched off in favor of the pack, which is spawned directly near the player (FeralPackSpawner): a companion can
    // only come with a spawn that vanilla makes, and those are too few to be sure of an encounter. Kept behind a flag
    // so that the two can be compared.
    private static final boolean ENABLED = false;

    // Candidate spots MobSpawns.scatter tries for one density companion.
    private static final int SCATTER_TRIES = 4;

    private FeralDensity() {
    }

    /**
     * Rolls for companions beside {@code mob}, which is about to spawn. Nothing happens for a mob that is not a
     * {@code MobCategory.MONSTER}, for one inside the Frontier, or while the mechanic is off ({@link #ENABLED}). It
     * never cancels the spawn, and it tags nothing: {@link FeralTagging#onHostileJoining} does.
     */
    static void rollOnSpawn(Mob mob, ServerLevel level) {
        if (!ENABLED) {
            return;
        }
        if (mob.getType().getCategory() != MobCategory.MONSTER) {
            return;
        }

        BlockPos spawnPos = mob.blockPosition();
        int frontierDistance = BorderAPI.frontierDistanceAt(level, spawnPos);
        if (frontierDistance <= 0) {
            return;
        }

        rollDensityCompanion(mob, level, spawnPos, frontierDistance);
    }

    /**
     * How many companions, and spawns them. {@link FeralLogic#expectedDensityCount} gives an expectation: the whole
     * part spawns, and the fraction is one more roll. 2.7 is always 2 and a 3rd 70% of the time. The count is held to
     * {@link FeralRules#densityMaxPerEvent()} and to the room under {@link FeralRules#maxAliveFeral()}.
     *
     * <p>The loader's finalize-spawn event comes once for each spawn that vanilla has decided on and has no say in how
     * many it tries, so this only approximates a higher spawn rate, as Sick Wildlife's does.
     */
    private static void rollDensityCompanion(Mob mob, ServerLevel level, BlockPos spawnPos, int frontierDistance) {
        double expected = FeralLogic.expectedDensityCount(frontierDistance, FeralRules.densityCountScale());
        if (expected <= 0.0) {
            return;
        }

        int count = MobSpawns.rollCount(expected, FeralRules.densityMaxPerEvent(), level.getRandom());

        // The one place that FeralRules.maxAliveFeral() is held: it is this mechanic, and not natural spawns or
        // tagging, that could build a wall of mobs and use up the mob cap.
        int room = FeralRules.maxAliveFeral() - countAliveFeral(level);
        if (room <= 0) {
            return;
        }
        count = Math.min(count, room);

        for (int i = 0; i < count; i++) {
            spawnDensityCompanion(mob, level, spawnPos);
        }
    }

    /** How many Feral mobs the level holds now, from presence; 0 while presence isn't ready. */
    private static int countAliveFeral(Level level) {
        return FeralPresence.of(level).map(FeralPresence::count).orElse(0);
    }

    /**
     * Spawns one more mob of {@code mob}'s type near {@code nearPos}, with {@code VANILLA} setup: vanilla's
     * {@code Mob#finalizeSpawn} runs and the loader's event does not, so a companion never brings companions of its
     * own. {@link FeralTagging#onHostileJoining} tags it as it joins.
     */
    private static void spawnDensityCompanion(Mob mob, ServerLevel level, BlockPos nearPos) {
        // Spread over ground that the player has to move through, and not in one clump to step around, see
        // FeralRules.DENSITY_COMPANION_SPREAD_RADIUS.
        BlockPos spot = MobSpawns.scatter(
                level, mob, nearPos, FeralRules.DENSITY_COMPANION_SPREAD_RADIUS, 1.0F, SCATTER_TRIES);

        // The spread can land inside a small Border. Skipped, since an extra hostile there would not be Feral and
        // nothing would ever clear it.
        if (BorderAPI.frontierDistanceAt(level, spot) <= 0) {
            return;
        }

        MobSpawns.spawn(level, mob.getType(), spot, MobSpawns.Setup.VANILLA);
    }
}
