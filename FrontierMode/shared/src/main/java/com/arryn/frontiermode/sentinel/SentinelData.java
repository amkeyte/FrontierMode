package com.arryn.frontiermode.sentinel;

import com.arryn.frontiermode.boss.ArmorReading;
import com.arryn.frontiermode.core.FrontierIds;
import com.arryn.frontiermode.core.WriteOutcome;
import com.arryn.satchel.common.platform.PlatformBound;
import com.arryn.satchel.common.util.MobData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

import java.util.Optional;
import java.util.UUID;

/**
 * A Sentinel's record on the mob: the {@code frontiermode:sentinel} MobData namespace holding
 * {@code bossId} and {@code scale}, and once it has read one its armor reading, {@code armorCapability} and
 * {@code armorMultiplier} (sentinels.md § The Sentinel record on the mob). "Is a Sentinel" is
 * "carries the namespace". The server's answer is this record; the client's is the synced
 * {@code SentinelFixture}, because MobData is server-only. Module code touches the mob's data only
 * through {@link MobData}.
 *
 * <p>Written once, before the mob joins the level, with {@code writeIfAbsent}: the first conversion
 * wins. The writer then calls {@code mob.refreshDimensions()}, because {@code EntityEvent.Size} fires
 * inside the {@code Entity} constructor, before MobData's container is attached.
 */
@PlatformBound(reason = "mob data namespace")
public final class SentinelData {

    public static final ResourceLocation NAMESPACE = FrontierIds.of("sentinel");

    private static final String KEY_BOSS_ID = "bossId";
    private static final String KEY_SCALE = "scale";
    private static final String KEY_ARMOR_CAPABILITY = "armorCapability";
    private static final String KEY_ARMOR_MULTIPLIER = "armorMultiplier";

    /** What the record holds. {@code bossId} never leaves the server; {@code scale} is fixed at conversion. */
    public record Facts(UUID bossId, float scale) {
    }

    private SentinelData() {
    }

    /** True if {@code entity} is a mob that carries the record. Safe before MobData's container is attached. */
    public static boolean has(Entity entity) {
        return entity instanceof Mob mob && MobData.has(mob, NAMESPACE);
    }

    /** The record on {@code mob}, if it carries one. */
    public static Optional<Facts> read(Mob mob) {
        CompoundTag tag = MobData.read(mob, NAMESPACE);
        if (!tag.hasUUID(KEY_BOSS_ID)) {
            return Optional.empty();
        }
        return Optional.of(new Facts(tag.getUUID(KEY_BOSS_ID), tag.getFloat(KEY_SCALE)));
    }

    /** The Sentinel's size multiplier, or {@code 1.0} for an entity that carries no record. */
    public static float scaleOf(Entity entity) {
        if (!has(entity)) {
            return 1.0F;
        }
        return MobData.read((Mob) entity, NAMESPACE).getFloat(KEY_SCALE);
    }

    /** Writes the record unless {@code mob} already carries one; {@link WriteOutcome#WRITTEN} if it wrote. */
    public static WriteOutcome writeIfAbsent(Mob mob, UUID bossId, float scale) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID(KEY_BOSS_ID, bossId);
        tag.putFloat(KEY_SCALE, scale);
        return MobData.writeIfAbsent(mob, NAMESPACE, tag) ? WriteOutcome.WRITTEN : WriteOutcome.ALREADY_PRESENT;
    }

    /** The armor reading {@code mob} holds, empty for a Sentinel that has not read one. */
    public static Optional<ArmorReading> readArmorReading(Mob mob) {
        CompoundTag tag = MobData.read(mob, NAMESPACE);
        if (!tag.contains(KEY_ARMOR_MULTIPLIER)) {
            return Optional.empty();
        }
        return Optional.of(new ArmorReading(tag.getDouble(KEY_ARMOR_CAPABILITY), tag.getDouble(KEY_ARMOR_MULTIPLIER)));
    }

    /** Saves the armor reading with {@code mob}, keeping the record's other keys: a write replaces the namespace. */
    public static void writeArmorReading(Mob mob, ArmorReading reading) {
        CompoundTag tag = MobData.read(mob, NAMESPACE);
        tag.putDouble(KEY_ARMOR_CAPABILITY, reading.capability());
        tag.putDouble(KEY_ARMOR_MULTIPLIER, reading.multiplier());
        MobData.write(mob, NAMESPACE, tag);
    }
}
