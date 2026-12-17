package com.arryn.satchel.common.platform;

import net.minecraft.Util;
import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforgespi.language.IModFileInfo;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * NeoForge's answers to {@link SatchelEnvironment}'s questions, read from {@code FMLEnvironment}, {@code FMLPaths},
 * {@code ModList} and {@code ServerLifecycleHooks}. {@code SatchelMod} installs it first in its constructor, so
 * every later ask finds it. The one place Satchel reads these four.
 */
@PlatformBound(reason = "environment")
public final class ForgeEnvironment implements SatchelEnvironment.Source {

    @Override
    public boolean isDedicatedServer() {
        return FMLEnvironment.dist.isDedicatedServer();
    }

    @Override
    public Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public Optional<Path> modResource(String modId, String... segments) {
        IModFileInfo mod = ModList.get().getModFileById(modId);
        return mod == null ? Optional.empty() : Optional.of(mod.getFile().findResource(segments));
    }

    @Override
    public Object serverRun() {
        return ServerLifecycleHooks.getCurrentServer();
    }

    /** 1.21.1 keeps the next tick time in nanoseconds. */
    @Override
    public long tickHeadroomMillis() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            throw new IllegalStateException("The tick headroom was asked while no server runs");
        }
        return TimeUnit.NANOSECONDS.toMillis(server.getNextTickTime() - Util.getNanos());
    }

    /** 1.21.1 has a tick rate that a command changes: a tick is as long as it asks. */
    @Override
    public long tickBudgetNanos() {
        return required().tickRateManager().nanosecondsPerTick();
    }

    @Override
    public boolean isSprinting() {
        return required().tickRateManager().isSprinting();
    }

    private static MinecraftServer required() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            throw new IllegalStateException("The tick rate was asked while no server runs");
        }
        return server;
    }
}
