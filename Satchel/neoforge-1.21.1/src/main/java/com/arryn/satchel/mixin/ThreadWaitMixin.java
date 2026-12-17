package com.arryn.satchel.mixin;

import com.arryn.satchel.common.monitor.GameSections;
import com.arryn.satchel.common.monitor.MonitorHook;
import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.util.thread.BlockableEventLoop;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

/**
 * Tells the monitor when the server thread is held until something is ready, and when it sleeps with nothing to run.
 * The loop class is shared by the client and by chunk work, so the monitor ignores a call from any thread but the
 * server's. It observes and changes nothing. {@code require} makes a target that did not take a load failure.
 */
@Mixin(BlockableEventLoop.class)
@PlatformBound(reason = "monitor")
@MonitorHook(why = "tells the monitor when the server thread is held and when it sleeps")
public abstract class ThreadWaitMixin {

    @Inject(method = "managedBlock", at = @At("HEAD"), require = 1)
    private void satchel$holdBegin(BooleanSupplier until, CallbackInfo ci) {
        GameSections.holdBegin();
    }

    @Inject(method = "managedBlock", at = @At("TAIL"), require = 1)
    private void satchel$holdEnd(BooleanSupplier until, CallbackInfo ci) {
        GameSections.holdEnd();
    }

    @Inject(method = "waitForTasks", at = @At("HEAD"), require = 1)
    private void satchel$sleepBegin(CallbackInfo ci) {
        GameSections.sleepBegin();
    }

    @Inject(method = "waitForTasks", at = @At("TAIL"), require = 1)
    private void satchel$sleepEnd(CallbackInfo ci) {
        GameSections.sleepEnd();
    }
}
