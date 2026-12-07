package com.arryn.frontiermode.core.server;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.world.level.Level;

/** Work handed to the server's own task queue, for common code that holds only a {@link Level}. */
public final class ServerTasks {

    private ServerTasks() {
    }

    /**
     * Queues {@code task} on the server thread, to run once the current tick's work is done. Nothing for a client's
     * level.
     */
    public static void nextTick(Level level, Runnable task) {
        MinecraftServer server = level.getServer();
        if (server != null) {
            server.tell(new TickTask(server.getTickCount() + 1, task));
        }
    }
}
