package com.arryn.frontiermode.difficulty;

import com.arryn.frontiermode.core.FrontierIds;
import com.arryn.satchel.common.platform.PlatformBound;
import com.arryn.satchel.common.util.MobData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;

import java.util.OptionalDouble;

/**
 * The ladder's data on a mob: the {@code frontiermode:ladder} MobData namespace, holding the rung and the two
 * multipliers. Module code touches a mob's stats only through {@link MobData}; nothing here reads or writes a raw
 * attribute. This class is the one place the namespace's tag is touched: what leaves it is a rung, a step, a
 * multiplier or a line of text, never the tag.
 */
// see wiki frontiermode/architecture/difficulty § Where the multipliers live
@PlatformBound(reason = "mob data namespace")
public final class Ladder {

    static final ResourceLocation NAMESPACE = FrontierIds.of("ladder");

    public static final String RUNG_ORDINARY = "ordinary";
    public static final String RUNG_ALLY = "ally";
    public static final String RUNG_FERAL = "feral";
    public static final String RUNG_SENTINEL = "sentinel";
    public static final String RUNG_KEEPER = "keeper";
    public static final String RUNG_KEEPER_SUMMON = "keeper_summon";

    private static final String KEY_RUNG = "rung";
    // Which step of the ladder the mob was put on (the Difficulty, a Keeper's path position, or the path
    // tip for Feral); 0 = none, as for a Keeper's summoned vex.
    private static final String KEY_STEP = "n";
    private static final String KEY_HEALTH = "health";
    private static final String KEY_DAMAGE = "damage";

    private Ladder() {
    }

    /** Whether some rung has already reached this mob. The first rung to reach a mob wins. */
    public static boolean claimed(Mob mob) {
        return !MobData.read(mob, NAMESPACE).isEmpty();
    }

    /**
     * Writes {@code rung} and its multipliers if no rung has reached {@code mob}, then scales its
     * maximum health and heals it to the new maximum. {@link RungOutcome#ALREADY_RUNG} if the mob was already
     * claimed and is left alone. {@code step} is what the mob's level was read as (0 if the rung has none, like
     * a Keeper's summoned vex): kept so the Info report can show it.
     */
    public static RungOutcome apply(Mob mob, String rung, int step, double healthMultiplier, double damageMultiplier) {
        CompoundTag tag = new CompoundTag();
        tag.putString(KEY_RUNG, rung);
        tag.putInt(KEY_STEP, step);
        tag.putDouble(KEY_HEALTH, healthMultiplier);
        tag.putDouble(KEY_DAMAGE, damageMultiplier);
        if (!MobData.writeIfAbsent(mob, NAMESPACE, tag)) {
            return RungOutcome.ALREADY_RUNG;
        }
        MobData.scaleMaxHealth(mob, NAMESPACE, healthMultiplier);
        // Vanilla setup can raise max health without healing (a leader zombie), so the mob is healed
        // to its final maximum rather than trusted to be at full already.
        mob.setHealth(mob.getMaxHealth());
        return RungOutcome.APPLIED;
    }

    /**
     * One line for the Info report: the mob's level, its rung and its two multipliers; empty if no rung
     * has reached it.
     */
    public static java.util.Optional<String> describe(Mob mob) {
        CompoundTag tag = MobData.read(mob, NAMESPACE);
        if (tag.isEmpty()) {
            return java.util.Optional.empty();
        }
        int step = tag.getInt(KEY_STEP);
        return java.util.Optional.of(String.format("%s rung%s, health x%.3f, damage x%.3f",
                tag.getString(KEY_RUNG), step > 0 ? ", level " + step : "",
                tag.getDouble(KEY_HEALTH), tag.getDouble(KEY_DAMAGE)));
    }

    /** The rung that reached {@code mob}, or {@code ""} if none has. */
    public static String rungOf(Mob mob) {
        return MobData.read(mob, NAMESPACE).getString(KEY_RUNG);
    }

    /**
     * The damage multiplier of whatever dealt {@code source}'s damage, read from its ladder record
     * ({@link MobData#readAttacker}); empty when the record holds none, which is every hit that did not come
     * from something a rung has reached.
     */
    static OptionalDouble damageMultiplierOf(DamageSource source) {
        CompoundTag ladder = MobData.readAttacker(source, NAMESPACE);
        return ladder.contains(KEY_DAMAGE, Tag.TAG_DOUBLE)
                ? OptionalDouble.of(ladder.getDouble(KEY_DAMAGE))
                : OptionalDouble.empty();
    }
}
