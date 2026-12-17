package com.arryn.satchel.mixin;

import com.arryn.satchel.common.monitor.GameSections;
import com.arryn.satchel.common.monitor.MonitorHook;
import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.profiling.ProfilerFiller;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tells the monitor that a server tick started, and gives it a place in the game's profiler for the tick, at the end
 * of the method that makes the profiler. It observes and changes nothing the game reads: the game's own profiler is
 * still the first listener. {@code require} makes a target that did not take a load failure.
 */
@Mixin(MinecraftServer.class)
@PlatformBound(reason = "monitor")
@MonitorHook(why = "tells the monitor a server tick started and adds its listener to the game's profiler")
public abstract class ServerTickMixin {

    @Shadow
    private ProfilerFiller profiler;

    @Inject(method = "startMetricsRecordingTick", at = @At("TAIL"), require = 1)
    private void satchel$tickStarted(CallbackInfo ci) {
        this.profiler = GameSections.tickStarted(this.profiler);
    }
}
