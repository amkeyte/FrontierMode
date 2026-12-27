package com.arryn.frontiermode.border.client;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/**
 * One playing loop of the low loop: looping, around the listener rather than at a place, and under the
 * Ambient/Environment slider. {@code WildsLoopTick} sets its volume and ends it. Client only.
 */
// see wiki frontiermode/architecture/wilds § The low loop
public final class WildsLoopSound extends AbstractTickableSoundInstance {

    public WildsLoopSound(SoundEvent sound) {
        super(sound, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
        this.looping = true;
        this.delay = 0;
        this.volume = 0.0F;
        this.relative = true;
        this.attenuation = SoundInstance.Attenuation.NONE;
    }

    public void setVolume(float value) {
        this.volume = value;
    }

    /** Ends this loop; the sound engine drops it on its next tick. */
    public void end() {
        stop();
    }

    // Without this a loop that starts at volume 0 is dropped.
    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public void tick() {
    }
}
