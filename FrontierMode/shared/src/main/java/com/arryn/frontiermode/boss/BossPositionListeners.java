package com.arryn.frontiermode.boss;

import com.arryn.frontiermode.boss.common.fixture.BossRecord;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;

/**
 * Where another module registers to hear that a boss's position has just been committed, so that Boss names none of
 * them. The Keeper module and the structure module do: a Cairn is planned at that moment, not when the record is
 * created.
 */
// see wiki frontiermode/architecture/cairn § Data model
public final class BossPositionListeners {

    private BossPositionListeners() {
    }

    private static final List<BiConsumer<Level, BossRecord>> LISTENERS =
            new CopyOnWriteArrayList<>();

    public static void register(BiConsumer<Level, BossRecord> listener) {
        LISTENERS.add(Objects.requireNonNull(listener, "listener"));
    }

    /** Called from one place, {@code Boss.advance}, right after a position commits. */
    static void fire(Level level, BossRecord record) {
        for (BiConsumer<Level, BossRecord> listener : LISTENERS) {
            listener.accept(level, record);
        }
    }
}
