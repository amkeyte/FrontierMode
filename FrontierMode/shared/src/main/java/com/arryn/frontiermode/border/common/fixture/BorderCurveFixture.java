package com.arryn.frontiermode.border.common.fixture;

import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.fixture.SatchelFixture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The level's intensity curves, any number of named ones to a Border. A sibling of {@link BordersFixture} in
 * {@link com.arryn.frontiermode.border.common.bundle.BordersBundle}, declared in {@code BorderJig.build()}. Curves are
 * set once and read on demand, so there is no tick.
 *
 * <p>A Border's curves go when it does: {@code BorderAPI.removeBorder} calls {@link #removeForBorder(UUID)}.
 */
// see wiki frontiermode/architecture/border-curve § Deletion: explicit, not orphaned
public final class BorderCurveFixture extends SatchelFixture {

    private static final String KEY_CURVES = "curves";

    private final List<BorderCurve> curves = new ArrayList<>();

    public BorderCurveFixture() {
        registerCustom(KEY_CURVES, this::saveCurves, this::loadCurves);
    }

    private void saveCurves(CompoundTag root) {
        Satchel.requireServer();

        ListTag list = new ListTag();
        for (BorderCurve curve : curves) {
            list.add(saveCurve(curve));
        }
        root.put(KEY_CURVES, list);
    }

    private void loadCurves(CompoundTag root) {
        curves.clear();
        if (!root.contains(KEY_CURVES, Tag.TAG_LIST)) {
            return;
        }

        ListTag list = root.getList(KEY_CURVES, Tag.TAG_COMPOUND);
        for (Tag t : list) {
            curves.add(loadCurve((CompoundTag) t));
        }
    }

    private static CompoundTag saveCurve(BorderCurve c) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("id", c.id());
        tag.putUUID("borderId", c.borderId());
        tag.putString("purpose", c.purpose());
        tag.putString("shape", c.shape().name());
        tag.putDouble("steepness", c.steepness());
        return tag;
    }

    private static BorderCurve loadCurve(CompoundTag tag) {
        return new BorderCurve(
                tag.getUUID("id"),
                tag.getUUID("borderId"),
                tag.getString("purpose"),
                Shape.valueOf(tag.getString("shape")),
                tag.getDouble("steepness")
        );
    }

    // ------------------------------------------------------------------
    // Queries
    // ------------------------------------------------------------------

    public List<BorderCurve> forBorder(UUID borderId) {
        return curves.stream()
                .filter(c -> c.borderId().equals(borderId))
                .toList();
    }

    public Optional<BorderCurve> forBorder(UUID borderId, String purpose) {
        return curves.stream()
                .filter(c -> c.borderId().equals(borderId) && c.purpose().equals(purpose))
                .findFirst();
    }

    // ------------------------------------------------------------------
    // Mutations
    // ------------------------------------------------------------------

     /**
      * <p>[Arryn] examine why the Result value is never used.
      */
    @SuppressWarnings("UnusedReturnValue")
    public BorderCurve create(UUID borderId, String purpose, Shape shape, double steepness) {
        Satchel.requireServer();
        Objects.requireNonNull(borderId, "borderId");
        Objects.requireNonNull(purpose, "purpose");
        Objects.requireNonNull(shape, "shape");

        BorderCurve curve = new BorderCurve(UUID.randomUUID(), borderId, purpose, shape, steepness);
        curves.add(curve);
        markDirty();
        return curve;
    }

    /**
     * Sets the Border's curve for {@code purpose}, replacing the one it has or creating it. The
     * replacement is a new record with a new {@code id}; callers find a curve through
     * {@link #forBorder(UUID, String)} and hold no ids.
     *
     * <p>For a consumer whose shape or steepness may be retuned: creating only when absent would
     * leave a world with the numbers it was first given.
     *
     * <p>[Arryn] examine why the Result value is never used.
     */
    @SuppressWarnings("UnusedReturnValue")
    public BorderCurve replace(UUID borderId, String purpose, Shape shape, double steepness) {
        Satchel.requireServer();
        Objects.requireNonNull(borderId, "borderId");
        Objects.requireNonNull(purpose, "purpose");
        Objects.requireNonNull(shape, "shape");

        curves.removeIf(c -> c.borderId().equals(borderId) && c.purpose().equals(purpose));
        BorderCurve curve = new BorderCurve(UUID.randomUUID(), borderId, purpose, shape, steepness);
        curves.add(curve);
        markDirty();
        return curve;
    }

    /**
     * Removes every curve of {@code borderId}, for {@code BorderAPI.removeBorder}.
     *
     * @return how many were removed; 0 is normal, for a Border with no curves.
     *
     * <p>[Arryn] examine why the Result value is never used.
     */
    @SuppressWarnings("UnusedReturnValue")
    public int removeForBorder(UUID borderId) {
        Satchel.requireServer();
        Objects.requireNonNull(borderId, "borderId");

        int before = curves.size();
        curves.removeIf(c -> c.borderId().equals(borderId));
        int removed = before - curves.size();

        if (removed > 0) {
            markDirty();
        }
        return removed;
    }

}
