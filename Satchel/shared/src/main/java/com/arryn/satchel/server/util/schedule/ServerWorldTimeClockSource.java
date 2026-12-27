package com.arryn.satchel.server.util.schedule;

import com.arryn.satchel.common.util.schedule.SchedulerClock;
import net.minecraft.server.MinecraftServer;

import java.util.function.LongSupplier;


/**
 * Meant as a clock on the server's world time. Unfinished: it is never given a server, so asking it the time
 * throws.
 */
public class ServerWorldTimeClockSource implements SchedulerClock {

    private final MinecraftServer server;

    /** Makes a clock that cannot be read yet. */
    public ServerWorldTimeClockSource() {
        server = null;// ServerLifecycleHooks.getCurrentServer();
    }

    @Override
    public LongSupplier elapsedSupplier() {
        return () -> server.overworld().getGameTime();
    }

    public long elapsed() {
        return elapsedSupplier().getAsLong();
    }
}
