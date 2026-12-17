package com.arryn.satchel.common.monitor;

import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.config.SatchelConfig;
import com.arryn.satchel.common.jig.guts.LogicalFoundation;
import com.arryn.satchel.common.jig.guts.LogicalSide;
import com.arryn.satchel.common.platform.SatchelEnvironment;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.util.profiling.metrics.MetricCategory;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * The game's own profiler, as a second listener beside the game's. It passes the game's sections and the counts the game
 * keeps to a {@link Monitor}, which is told when each tick starts by the hook that adds this listener, and so hears
 * about the tick's end when the next one begins.
 *
 * <p>
 * The static methods are what the mixins call, one line each. They find the server's monitor themselves, since a mixin
 * runs on the game's thread before any side is bound to it, and do nothing while the monitor is switched off or the
 * server has no foundation yet. The game's own profiler goes on working: what it was given it is still given.
 */
public final class GameSections implements ProfilerFiller {

    private final Monitor monitor;

    private GameSections(Monitor monitor) {
        this.monitor = monitor;
    }

    // ---------------------------------------------------------------
    // The hooks
    // ---------------------------------------------------------------

    /**
     * A server tick started. Returns the profiler the game uses for it: {@code game} alone while the monitor is off, else
     * {@code game} and a listener for the monitor.
     */
    public static ProfilerFiller tickStarted(ProfilerFiller game) {
        Monitor monitor = serverMonitor();
        if (monitor == null) return game;
        long budget = SatchelEnvironment.tickBudgetNanos();
        long behind = budget - SatchelEnvironment.tickHeadroomMillis() * 1_000_000L;
        monitor.tickStarted(budget, behind, SatchelEnvironment.isSprinting());
        return ProfilerFiller.tee(game, new GameSections(monitor));
    }

    /** The server thread is held until something is ready. */
    public static void holdBegin() {
        Monitor monitor = serverMonitor();
        if (monitor != null) monitor.holdBegin();
    }

    /** The hold ended. */
    public static void holdEnd() {
        Monitor monitor = serverMonitor();
        if (monitor != null) monitor.holdEnd();
    }

    /** The server thread has nothing to run. */
    public static void sleepBegin() {
        Monitor monitor = serverMonitor();
        if (monitor != null) monitor.idleBegin();
    }

    /** The server thread has work again. */
    public static void sleepEnd() {
        Monitor monitor = serverMonitor();
        if (monitor != null) monitor.idleEnd();
    }

    /** The server's monitor, or null while the monitor is switched off or the server has no foundation yet. */
    @SuppressWarnings("deprecation")
    private static Monitor serverMonitor() {
        if (!SatchelConfig.MONITOR_ENABLED.get()) return null;
        Optional<LogicalFoundation> foundation = Satchel.foundationFor(LogicalSide.SERVER);
        return foundation.isPresent() ? foundation.get().monitor() : null;
    }

    // ---------------------------------------------------------------
    // The game's profiler
    // ---------------------------------------------------------------

    @Override
    public void startTick() {}

    @Override
    public void endTick() {}

    @Override
    public void push(String name) {
        monitor.pushSection(name);
    }

    @Override
    public void push(Supplier<String> name) {
        monitor.pushSection(name);
    }

    @Override
    public void pop() {
        monitor.popSection();
    }

    @Override
    public void popPush(String name) {
        monitor.popPushSection(name);
    }

    @Override
    public void popPush(Supplier<String> name) {
        monitor.popPushSection(name);
    }

    @Override
    public void markForCharting(MetricCategory category) {}

    @Override
    public void incrementCounter(String name, int amount) {
        switch (name) {
            case "getChunk" -> monitor.count(MonitorItem.Count.CHUNK_LOOKUPS, amount);
            case "getChunkCacheMiss" -> monitor.count(MonitorItem.Count.LOOKUP_MISSES, amount);
            case "getEntities" -> monitor.count(MonitorItem.Count.AREA_SEARCHES, amount);
            default -> {}
        }
    }

    @Override
    public void incrementCounter(Supplier<String> name, int amount) {}
}
