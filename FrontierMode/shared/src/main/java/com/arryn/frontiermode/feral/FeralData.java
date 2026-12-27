package com.arryn.frontiermode.feral;

import com.arryn.frontiermode.core.FrontierIds;
import com.arryn.frontiermode.core.WriteOutcome;
import com.arryn.satchel.common.platform.PlatformBound;
import com.arryn.satchel.common.util.MobData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

import java.util.Optional;
import java.util.OptionalInt;

/**
 * A Feral mob's record on the mob: the {@code frontiermode:feral} MobData namespace. "Is this Feral" is "does
 * the mob carry the namespace". The record is the identity, not the stat rung: Feral's multipliers sit in the
 * {@code frontiermode:ladder} namespace under the {@code feral} rung.
 *
 * <ul>
 *   <li>{@code distance}: the frontier distance, in blocks past the Frontier, at which the mob was
 *   tagged. Always present and always positive, which keeps the compound non-empty (MobData removes a
 *   namespace whose compound is empty). It drives no stat.</li>
 *   <li>{@code pack}: {@code true} for a pack member, absent for an ambient Feral.</li>
 *   <li>{@code layer}: the Wilds' layer when the mob was tagged, the path tip's position the {@code feral} rung
 *   reads; absent when there was no path tip. The armor read at each hit is made against it.</li>
 * </ul>
 *
 * <p>Server-only: MobData is not synced. The record dies with the mob, so no record outside it can go
 * stale. Module code touches the mob's data only through {@link MobData}.
 */
// see wiki frontiermode/architecture/feral/records § The Feral record on the mob
@PlatformBound(reason = "mob data namespace")
public final class FeralData {

    public static final ResourceLocation NAMESPACE = FrontierIds.of("feral");

    private static final String KEY_DISTANCE = "distance";
    private static final String KEY_PACK = "pack";
    private static final String KEY_LAYER = "layer";

    /** What the record holds of the tagging; nothing about armor is kept. */
    public record Facts(int distance, boolean pack, OptionalInt layer) {
    }

    private FeralData() {
    }

    /** True if {@code entity} is a mob that carries the record. */
    public static boolean has(Entity entity) {
        return entity instanceof Mob mob && MobData.has(mob, NAMESPACE);
    }

    /** The record on {@code mob}, if it carries one. */
    public static Optional<Facts> read(Mob mob) {
        CompoundTag tag = MobData.read(mob, NAMESPACE);
        if (!tag.contains(KEY_DISTANCE)) {
            return Optional.empty();
        }
        OptionalInt layer = tag.contains(KEY_LAYER) ? OptionalInt.of(tag.getInt(KEY_LAYER)) : OptionalInt.empty();
        return Optional.of(new Facts(tag.getInt(KEY_DISTANCE), tag.getBoolean(KEY_PACK), layer));
    }

    /** True if {@code mob} carries the record and it marks a pack member. */
    public static boolean isPack(Mob mob) {
        return MobData.read(mob, NAMESPACE).getBoolean(KEY_PACK);
    }

    /**
     * Writes the record unless {@code mob} already carries one; {@link WriteOutcome#WRITTEN} if it wrote.
     * {@code distance} must be positive. {@code layer} is the path tip's position, empty with no path tip; a
     * position below 1 is not a layer and is left out.
     */
    public static WriteOutcome writeIfAbsent(Mob mob, int distance, boolean pack, OptionalInt layer) {
        CompoundTag tag = new CompoundTag();
        tag.putInt(KEY_DISTANCE, distance);
        if (pack) {
            tag.putBoolean(KEY_PACK, true);
        }
        if (layer.isPresent() && layer.getAsInt() >= 1) {
            tag.putInt(KEY_LAYER, layer.getAsInt());
        }
        return MobData.writeIfAbsent(mob, NAMESPACE, tag) ? WriteOutcome.WRITTEN : WriteOutcome.ALREADY_PRESENT;
    }
}
