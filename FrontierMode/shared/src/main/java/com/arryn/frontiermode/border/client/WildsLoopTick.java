package com.arryn.frontiermode.border.client;

import com.arryn.frontiermode.FrontierRegisters;
import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.border.common.BorderConstants;
import com.arryn.frontiermode.border.common.WildsLoopKind;
import com.arryn.frontiermode.border.common.WildsLoopLogic;
import com.arryn.frontiermode.border.common.fixture.WildsLoopMixFixture;
import com.arryn.satchel.common.jig.guts.ScopeInfo;
import com.arryn.satchel.common.jig.player.PlayerScope;
import com.arryn.satchel.common.trinket.Ticking;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;

/**
 * The low loop (wiki wilds.md § The low loop): the looping sound under the Wilds, a Trinket on the client player host
 * that acts for the local player alone. The client holds its level's Borders, so it reads the distance past the
 * Frontier itself; nothing is sent and the server has no part. Each tick it moves the swell every loop is scaled by
 * toward the distance, picks the loop that fits the land, and fades the playing loops to match.
 *
 * <p>A contribution names its class at mod init on every side, so it is contributed with a lambda: a dedicated server
 * never constructs one, and never loads the client types its body names.
 */
public final class WildsLoopTick implements Ticking {

    // One playing loop and its own fade, 0 to 1.
    private static final class Loop {

        private final WildsLoopSound sound;
        private double fade;

        private Loop(WildsLoopSound sound) {
            this.sound = sound;
        }
    }

    private final Map<WildsLoopKind, Loop> loops = new EnumMap<>(WildsLoopKind.class);

    // The one value every loop is scaled by; it follows the distance past the Frontier.
    private double swell;

    // The step back to silence, taken from the swell on the tick the player came back inside; 0 while out.
    private double homeStep;

    // The land's kind as last logged, so the log says each change once.
    private WildsLoopKind land;

    @Override
    public void onAttach(ScopeInfo info) {
        OUT.debug("[Border] WildsLoopTick attached to " + info.debugName());
    }

    @Override
    public void onDetach(ScopeInfo info) {
        silence();
    }

    @Override
    public void onTickAfter(ScopeInfo info) {
        Player player = Minecraft.getInstance().player;
        if (player == null || !info.scope().uuid().equals(new PlayerScope(player).uuid())) {
            return;
        }
        Level level = player.level();
        if (level.dimension() != Level.OVERWORLD) {
            silence();
            return;
        }
        int distance = BorderAPI.frontierDistanceAt(level, player.blockPosition());
        moveSwell(distance);
        if (distance == 0 && swell == 0.0) {
            silence();
            return;
        }
        WildsLoopKind kind = landKind(player);
        if (kind != land) {
            land = kind;
            OUT.debug("[Border] WildsLoopTick: land loop " + kind + ", " + distance + " block(s) past the Frontier");
        }
        play(level, EnumSet.of(WildsLoopKind.SCOURGE, kind));
    }

    // Out in the Wilds the swell moves toward what the distance asks; back inside it falls in even steps.
    private void moveSwell(int distance) {
        if (distance > 0) {
            homeStep = 0.0;
            swell = WildsLoopLogic.approach(swell, WildsLoopLogic.swellTarget(distance));
        } else if (swell > 0.0) {
            if (homeStep == 0.0) {
                homeStep = WildsLoopLogic.homeStep(swell);
            }
            swell = WildsLoopLogic.stepHome(swell, homeStep);
        }
    }

    // Fades the wanted loops in and every other one out, and starts a wanted one the sound engine is not playing: a
    // change of dimension or a resource reload stops every sound.
    private void play(Level level, EnumSet<WildsLoopKind> wanted) {
        for (WildsLoopKind kind : wanted) {
            if (!loops.containsKey(kind)) {
                soundFor(kind).ifPresent(sound -> loops.put(kind, new Loop(new WildsLoopSound(sound))));
            }
        }
        SoundManager sounds = Minecraft.getInstance().getSoundManager();
        Optional<WildsLoopMixFixture> mix = BorderAPI.LOOP_MIX(level);
        Iterator<Map.Entry<WildsLoopKind, Loop>> playing = loops.entrySet().iterator();
        while (playing.hasNext()) {
            Map.Entry<WildsLoopKind, Loop> entry = playing.next();
            Loop loop = entry.getValue();
            boolean fits = wanted.contains(entry.getKey());
            loop.fade = WildsLoopLogic.approach(loop.fade, fits ? 1.0 : 0.0);
            if (!fits && loop.fade == 0.0) {
                loop.sound.end();
                playing.remove();
                continue;
            }
            float gain = mix.map(m -> m.gain(entry.getKey())).orElse(1.0F);
            loop.sound.setVolume((float) (swell * loop.fade) * gain);
            if (!sounds.isActive(loop.sound)) {
                sounds.play(loop.sound);
            }
        }
    }

    private void silence() {
        if (!loops.isEmpty()) {
            loops.values().forEach(loop -> loop.sound.end());
            loops.clear();
            OUT.debug("[Border] WildsLoopTick: loops stopped");
        }
        swell = 0.0;
        homeStep = 0.0;
        land = null;
    }

    // The first that fits, read at the player's eyes (wilds.md § The low loop).
    private static WildsLoopKind landKind(Player player) {
        if (player.isUnderWater()) {
            return WildsLoopKind.UNDERWATER;
        }
        Level level = player.level();
        BlockPos eye = BlockPos.containing(player.getEyePosition());
        if (level.getBrightness(LightLayer.SKY, eye) == 0
                && level.getHeight(Heightmap.Types.MOTION_BLOCKING, eye.getX(), eye.getZ()) - eye.getY()
                > BorderConstants.WILDS_LOOP_CAVE_DEPTH) {
            return WildsLoopKind.CAVES;
        }
        Holder<Biome> biome = level.getBiome(eye);
        if (biome.value().getBaseTemperature() < BorderConstants.WILDS_LOOP_SNOW_TEMPERATURE
                || biome.is(Biomes.DEEP_FROZEN_OCEAN)) {
            return WildsLoopKind.SNOW;
        }
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_BEACH) || biome.is(Biomes.STONY_SHORE)) {
            return WildsLoopKind.OCEAN;
        }
        if (biome.is(Biomes.SWAMP) || biome.is(Biomes.MANGROVE_SWAMP)) {
            return WildsLoopKind.SWAMP;
        }
        if (biome.is(BiomeTags.IS_FOREST) || biome.is(BiomeTags.IS_TAIGA) || biome.is(BiomeTags.IS_JUNGLE)
                || biome.is(Biomes.CHERRY_GROVE)) {
            return WildsLoopKind.FOREST;
        }
        if (biome.is(Biomes.DESERT) || biome.is(BiomeTags.IS_BADLANDS) || biome.is(BiomeTags.IS_SAVANNA)) {
            return WildsLoopKind.DESERT;
        }
        // The mountain wind.
        if ((biome.is(BiomeTags.IS_MOUNTAIN) || biome.is(BiomeTags.IS_HILL)) && !biome.is(Biomes.MEADOW)) {
            return WildsLoopKind.SNOW;
        }
        return WildsLoopKind.OTHER;
    }

    // Empty for a kind whose file is not made yet.
    private static Optional<SoundEvent> soundFor(WildsLoopKind kind) {
        return switch (kind) {
            case SCOURGE -> Optional.of(FrontierRegisters.WILDS_LOOP_SCOURGE.get());
            case FOREST -> Optional.of(FrontierRegisters.WILDS_LOOP_FOREST.get());
            case SWAMP -> Optional.of(FrontierRegisters.WILDS_LOOP_SWAMP.get());
            case DESERT -> Optional.of(FrontierRegisters.WILDS_LOOP_DESERT.get());
            case SNOW -> Optional.of(FrontierRegisters.WILDS_LOOP_SNOW.get());
            case CAVES -> Optional.of(FrontierRegisters.WILDS_LOOP_CAVES.get());
            case OTHER -> Optional.of(FrontierRegisters.WILDS_LOOP_OTHER.get());
            case OCEAN, UNDERWATER -> Optional.empty();
        };
    }
}
