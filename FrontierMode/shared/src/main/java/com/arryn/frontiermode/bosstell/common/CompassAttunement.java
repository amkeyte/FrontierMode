package com.arryn.frontiermode.bosstell.common;

import com.arryn.frontiermode.core.FrontierIds;
import com.arryn.satchel.common.platform.PlatformBound;
import com.arryn.satchel.common.util.Ids;
import com.arryn.satchel.common.util.StackData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The lock on a compass's item stack (special-compass.md § The item-NBT attunement wrapper): one entry in the compass's
 * own namespace, read and written only through Satchel's {@link StackData}, so nothing outside this class sees a key or a
 * tag. The needle and the tooltip are drawn from it, and it reaches the client with the stack.
 *
 * <p>Three writes and no others, each of the whole entry: {@link #lock}, {@link #moveTarget} and {@link #clear}. An entry
 * that is absent, or that cannot be read, is no lock.
 */
@PlatformBound(reason = "stack data namespace")
public final class CompassAttunement {

    private static final ResourceLocation NAMESPACE = FrontierIds.of("compass");
    private static final String KEY_BOSS_ID = "bossId";
    private static final String KEY_TARGET_POS = "targetPos";
    private static final String KEY_TARGET_LEVEL = "targetLevel";
    private static final String KEY_OWNER_ID = "ownerId";
    private static final String KEY_BOSS_LEVEL = "bossLevel";
    private static final String KEY_LOCKED_ENCHANT_LEVEL = "lockedEnchantLevel";
    private static final String KEY_LEVELS_GAINED = "levelsGained";
    private static final String KEY_ADMIN = "admin";

    /**
     * What a compass is locked to.
     *
     * @param bossId             the boss
     * @param target             where the needle points; empty only on an Admin Compass whose boss has no position yet
     * @param ownerId            the player who set the lock
     * @param bossLevel          the Keeper's path position, for the tooltip; it never changes
     * @param lockedEnchantLevel the enchant the lock was made under, as {@link CompassLogic} counts them
     * @param levelsGained       the levels of Intuition gained since the search that found this Keeper, and 0 for every
     *                           other lock
     * @param admin              whether this is the Admin Compass, which only its command makes
     */
    public record Lock(UUID bossId, Optional<GlobalPos> target, UUID ownerId, int bossLevel, int lockedEnchantLevel,
                       int levelsGained, boolean admin) {

        public Lock {
            Objects.requireNonNull(bossId, "bossId");
            Objects.requireNonNull(target, "target");
            Objects.requireNonNull(ownerId, "ownerId");
        }

        /** Whether the refresh writes the target again and again; see {@link CompassLogic#isFollowed}. */
        public boolean followed() {
            return CompassLogic.isFollowed(lockedEnchantLevel);
        }
    }

    private CompassAttunement() {
    }

    /** The stack's lock, or empty for a compass that has none. */
    public static Optional<Lock> lockOf(ItemStack stack) {
        CompoundTag root = StackData.read(stack, NAMESPACE);
        if (!root.hasUUID(KEY_BOSS_ID) || !root.hasUUID(KEY_OWNER_ID)) {
            return Optional.empty();
        }
        return Optional.of(new Lock(root.getUUID(KEY_BOSS_ID), readTarget(root), root.getUUID(KEY_OWNER_ID),
                root.getInt(KEY_BOSS_LEVEL), root.getInt(KEY_LOCKED_ENCHANT_LEVEL), root.getInt(KEY_LEVELS_GAINED),
                root.getBoolean(KEY_ADMIN)));
    }

    /** The player who set the stack's lock, or empty for a compass that has none. */
    public static Optional<UUID> ownerId(ItemStack stack) {
        return lockOf(stack).map(Lock::ownerId);
    }

    /** Whether the stack is an Admin Compass. */
    public static boolean isAdmin(ItemStack stack) {
        return lockOf(stack).map(Lock::admin).orElse(false);
    }

    /** Sets the stack's lock, replacing any it had. */
    public static void lock(ItemStack stack, Lock lock) {
        CompoundTag root = new CompoundTag();
        root.putUUID(KEY_BOSS_ID, lock.bossId());
        lock.target().ifPresent(target -> {
            root.putIntArray(KEY_TARGET_POS,
                    new int[]{target.pos().getX(), target.pos().getY(), target.pos().getZ()});
            root.putString(KEY_TARGET_LEVEL, target.dimension().location().toString());
        });
        root.putUUID(KEY_OWNER_ID, lock.ownerId());
        root.putInt(KEY_BOSS_LEVEL, lock.bossLevel());
        root.putInt(KEY_LOCKED_ENCHANT_LEVEL, lock.lockedEnchantLevel());
        root.putInt(KEY_LEVELS_GAINED, lock.levelsGained());
        root.putBoolean(KEY_ADMIN, lock.admin());
        StackData.write(stack, NAMESPACE, root);
    }

    /** Points the stack's lock at {@code target}. Nothing is written for a compass with no lock, or one that points there. */
    public static void moveTarget(ItemStack stack, GlobalPos target) {
        Optional<GlobalPos> moved = Optional.of(target);
        lockOf(stack).filter(lock -> !lock.target().equals(moved)).ifPresent(lock -> lock(stack, new Lock(
                lock.bossId(), moved, lock.ownerId(), lock.bossLevel(), lock.lockedEnchantLevel(), lock.levelsGained(),
                lock.admin())));
    }

    /** Removes the stack's lock, which leaves it as if it never had one. */
    public static void clear(ItemStack stack) {
        StackData.write(stack, NAMESPACE, new CompoundTag());
    }

    private static Optional<GlobalPos> readTarget(CompoundTag root) {
        int[] xyz = root.getIntArray(KEY_TARGET_POS);
        if (xyz.length != 3) {
            return Optional.empty();
        }
        return Ids.parse(root.getString(KEY_TARGET_LEVEL)).map(level -> GlobalPos.of(
                ResourceKey.create(Registries.DIMENSION, level), new BlockPos(xyz[0], xyz[1], xyz[2])));
    }
}
