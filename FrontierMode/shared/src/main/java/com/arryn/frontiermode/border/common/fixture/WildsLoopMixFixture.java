package com.arryn.frontiermode.border.common.fixture;

import com.arryn.frontiermode.border.common.BorderRules;
import com.arryn.frontiermode.border.common.WildsLoopKind;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.fixture.SatchelFixture;
import net.minecraft.nbt.CompoundTag;

import java.util.EnumMap;
import java.util.Map;

/**
 * The low loop's gains as the client sees them: a Tunable is the server's and the loop is the client's, so the level
 * carries them. A sibling fixture in the Borders' bundle. On the server its tick copies {@code BorderRules}' values in
 * and marks a change only when one differs; the client reads them, and every gain is 1 until the first parcel lands.
 */
// see wiki frontiermode/architecture/wilds § The low loop
public final class WildsLoopMixFixture extends SatchelFixture {

    private static final String KEY_GAINS = "gains";

    private final Map<WildsLoopKind, Float> gains = new EnumMap<>(WildsLoopKind.class);

    public WildsLoopMixFixture() {
        registerCustom(KEY_GAINS, this::saveGains, this::loadGains);
    }

    private void saveGains(CompoundTag root) {
        CompoundTag tag = new CompoundTag();
        gains.forEach((kind, gain) -> tag.putFloat(kind.name(), gain));
        root.put(KEY_GAINS, tag);
    }

    private void loadGains(CompoundTag root) {
        gains.clear();
        CompoundTag tag = root.getCompound(KEY_GAINS);
        for (WildsLoopKind kind : WildsLoopKind.values()) {
            if (tag.contains(kind.name())) {
                gains.put(kind, tag.getFloat(kind.name()));
            }
        }
    }

    @Override
    public void onJigTick() {
        if (!isReady() || !Satchel.isServer()) {
            return;
        }
        boolean changed = false;
        for (WildsLoopKind kind : WildsLoopKind.values()) {
            float gain = BorderRules.loopGain(kind);
            if (gain != gain(kind)) {
                gains.put(kind, gain);
                changed = true;
            }
        }
        if (changed) {
            markDirty();
        }
    }

    /** The gain of the loop for {@code kind}. */
    public float gain(WildsLoopKind kind) {
        return gains.getOrDefault(kind, 1.0F);
    }
}
