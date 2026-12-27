package com.arryn.frontiermode.boss;

import com.arryn.frontiermode.core.FrontierIds;
import com.arryn.satchel.common.platform.PlatformBound;
import com.arryn.satchel.common.util.MobData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;

import java.util.Optional;
import java.util.UUID;

/**
 * What a boss's body carries: the {@code frontiermode:boss} MobData namespace. It holds the damage tally,
 * {@code playerDamage}, the health players' own hits have removed from this body less what has healed back. It is the
 * durable copy of the working copy on {@link Boss}: written whenever the working copy changes and read back when the
 * body attaches, so a chunk unload, a quit and a restart keep it. It is saved with the body and dies with it, so no
 * record outside the body can go stale. A new body has no namespace, and a body with none reads as a zero tally. Armor
 * is read at every hit and kept nowhere.
 *
 * <p>It also holds two things written at materialize: {@code bossId}, the boss this is a body of, so that one no record
 * names can be told from an ordinary mob, and {@code staysOnPeaceful}, for a body whose kind stays on Peaceful, so the
 * despawn check answers from the body alone.
 *
 * <p>Server-only: MobData is not synced. This class is the one place the tag is touched, so {@code Boss} and
 * {@code Recovery} see numbers and a record, never a tag.
 */
// see wiki frontiermode/architecture/boss/lifecycle § What counts as a defeat,
//     wiki frontiermode/architecture/boss/held-bodies § An extra body
@PlatformBound(reason = "mob data namespace")
public final class BossData {

    public static final ResourceLocation NAMESPACE = FrontierIds.of("boss");

    private static final String KEY_PLAYER_DAMAGE = "playerDamage";

    private static final String KEY_BOSS_ID = "bossId";

    private static final String KEY_STAYS_ON_PEACEFUL = "staysOnPeaceful";

    private BossData() {
    }

    /** The tally saved with {@code mob}, or zero for a body that carries none. */
    public static double playerDamage(Mob mob) {
        return MobData.read(mob, NAMESPACE).getDouble(KEY_PLAYER_DAMAGE);
    }

    /** Saves the tally with {@code mob}, replacing the tally it held and keeping the namespace's other keys. */
    public static void writePlayerDamage(Mob mob, double playerDamage) {
        CompoundTag tag = MobData.read(mob, NAMESPACE);
        tag.putDouble(KEY_PLAYER_DAMAGE, playerDamage);
        MobData.write(mob, NAMESPACE, tag);
    }

    /** The boss {@code mob} was spawned as a body of, or empty for a mob that never was one. */
    public static Optional<UUID> bossId(Mob mob) {
        CompoundTag tag = MobData.read(mob, NAMESPACE);
        return tag.hasUUID(KEY_BOSS_ID) ? Optional.of(tag.getUUID(KEY_BOSS_ID)) : Optional.empty();
    }

    /** Marks {@code mob} as a body of {@code bossId}, keeping the namespace's other keys. */
    public static void writeBossId(Mob mob, UUID bossId) {
        CompoundTag tag = MobData.read(mob, NAMESPACE);
        tag.putUUID(KEY_BOSS_ID, bossId);
        MobData.write(mob, NAMESPACE, tag);
    }

    /** Whether {@code mob} was marked at materialize as a body whose kind stays on Peaceful. */
    public static boolean staysOnPeaceful(Mob mob) {
        return MobData.read(mob, NAMESPACE).getBoolean(KEY_STAYS_ON_PEACEFUL);
    }

    /** Marks {@code mob} as a body whose kind stays on Peaceful, keeping the namespace's other keys. */
    public static void markStaysOnPeaceful(Mob mob) {
        CompoundTag tag = MobData.read(mob, NAMESPACE);
        tag.putBoolean(KEY_STAYS_ON_PEACEFUL, true);
        MobData.write(mob, NAMESPACE, tag);
    }
}
