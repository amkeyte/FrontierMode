package com.arryn.frontiermode;

import com.arryn.frontiermode.border.server.commands.BorderSelectorArgumentTypeInfo;
import com.arryn.frontiermode.boss.server.commands.BossSelectorArgumentTypeInfo;
import com.arryn.frontiermode.core.FrontierRegistrar;
import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.commands.synchronization.ArgumentTypeInfo;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.sounds.SoundEvent;

import java.util.function.Supplier;

/**
 * The mod's own registrations: the two command argument types, the sounds and the amethyst particle. Each is registered
 * through {@link FrontierRegistrar}, and each line's mod entry installs that first.
 */
@PlatformBound(reason = "registration")
public final class FrontierRegisters {

    private FrontierRegisters() {
    }

    /** Loads this class, which registers on load. {@code FrontierBoot} calls it once the registrar is installed. */
    static void load() {
    }

    public static final Supplier<ArgumentTypeInfo<?, ?>> BORDER_SELECTOR =
            FrontierRegistrar.argumentType("border_selector", BorderSelectorArgumentTypeInfo::new);

    public static final Supplier<ArgumentTypeInfo<?, ?>> BOSS_SELECTOR =
            FrontierRegistrar.argumentType("boss_selector", BossSelectorArgumentTypeInfo::new);

    // Everything purple that means a Keeper.
    // see wiki frontiermode/architecture/effects § A shared amethyst particle
    public static final Supplier<SimpleParticleType> AMETHYST_PARTICLE = FrontierRegistrar.particle("amethyst");

    // The two sounds a player hears on crossing out of the Frontier, both on one tick: a mono cue that stays where
    // they crossed, and a stereo hit that stays with them.
    public static final Supplier<SoundEvent> ENTRY_CUE = FrontierRegistrar.sound("entry_cue");
    public static final Supplier<SoundEvent> ENTRY_CUE_HEAD = FrontierRegistrar.sound("entry_cue_head");

    // The five clips of a boss's ambient tell, played in turn (BossTellFixture).
    public static final Supplier<SoundEvent> BOSS_TELL_1 = FrontierRegistrar.sound("boss_tell_1");
    public static final Supplier<SoundEvent> BOSS_TELL_2 = FrontierRegistrar.sound("boss_tell_2");
    public static final Supplier<SoundEvent> BOSS_TELL_3 = FrontierRegistrar.sound("boss_tell_3");
    public static final Supplier<SoundEvent> BOSS_TELL_4 = FrontierRegistrar.sound("boss_tell_4");
    public static final Supplier<SoundEvent> BOSS_TELL_5 = FrontierRegistrar.sound("boss_tell_5");

    // Ambient unease in the Wilds, one event over several one-shot clips.
    // see wiki frontiermode/architecture/wilds § Ambient unease
    public static final Supplier<SoundEvent> WILDS_UNEASE = FrontierRegistrar.sound("wilds_unease");

    // The low loop under the Wilds, one looping event for each kind.
    // see wiki frontiermode/architecture/wilds § The low loop
    public static final Supplier<SoundEvent> WILDS_LOOP_SCOURGE = FrontierRegistrar.sound("wilds_loop_scourge");
    public static final Supplier<SoundEvent> WILDS_LOOP_FOREST = FrontierRegistrar.sound("wilds_loop_forest");
    public static final Supplier<SoundEvent> WILDS_LOOP_SWAMP = FrontierRegistrar.sound("wilds_loop_swamp");
    public static final Supplier<SoundEvent> WILDS_LOOP_DESERT = FrontierRegistrar.sound("wilds_loop_desert");
    public static final Supplier<SoundEvent> WILDS_LOOP_SNOW = FrontierRegistrar.sound("wilds_loop_snow");
    public static final Supplier<SoundEvent> WILDS_LOOP_CAVES = FrontierRegistrar.sound("wilds_loop_caves");
    public static final Supplier<SoundEvent> WILDS_LOOP_OCEAN = FrontierRegistrar.sound("wilds_loop_ocean");
    public static final Supplier<SoundEvent> WILDS_LOOP_UNDERWATER = FrontierRegistrar.sound("wilds_loop_underwater");
    public static final Supplier<SoundEvent> WILDS_LOOP_OTHER = FrontierRegistrar.sound("wilds_loop_other");

    // The Cairn pulse's ping.
    public static final Supplier<SoundEvent> CAIRN_PING = FrontierRegistrar.sound("cairn_ping");

    // The Edge Stone's poof where it crosses the Frontier line.
    public static final Supplier<SoundEvent> EDGE_STONE = FrontierRegistrar.sound("edge_stone");
}
