package com.arryn.frontiermode.border.common.fixture;

import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.border.common.BorderConstants;
import com.arryn.frontiermode.border.common.bundle.BorderPlayerBundle;
import com.arryn.frontiermode.effects.EffectsMod;
import com.arryn.frontiermode.effects.server.EffectsAPI;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.fixture.SatchelFixture;
import com.arryn.satchel.common.jig.player.PlayerScope;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;

import java.util.List;

/**
 * Sick Wildlife's cosmetic tell: poison-colored particles and hurt sounds, now and then, on passive mobs out in the
 * Wilds near a player. Nothing here harms or removes a mob, and one carried back across the Frontier is simply left
 * alone.
 *
 * <p>It goes by each {@link Animal}'s own position and not the player's. A player just inside the Frontier sees the
 * tells on the animals outside it, and an animal still inside shows none to a player standing outside.
 *
 * <p>A sibling of {@link BorderPlayerStatusFixture} in {@link BorderPlayerBundle} that uses none of its data.
 * Player-scoped, so each player has a cadence of their own. It keeps no persisted state.
 *
 * <p>How densely the animals spawn is {@code SickWildlife}'s, at spawn time.
 */
// see wiki frontiermode/design/wilds § Sensory design, wiki frontiermode/architecture/wilds § Where this lives
public final class WildsTellFixture extends SatchelFixture {

    // One random source for every player's fixture.
    private static final RandomSource RNG = RandomSource.create();

    // Ticks since this player's last pass. A restart sets it back to 0, which does no harm.
    private int tickCounter = 0;

    @Override
    public void onJigTick() {
        Satchel.requireServer();

        tickCounter++;
        if (tickCounter < BorderConstants.WILDLIFE_TELL_INTERVAL_TICKS) {
            return;
        }
        tickCounter = 0;

        PlayerScope playerScope = (PlayerScope) scope();
        Player player = playerScope.player();
        Level level = player.level();

        // Read once for the pass; each animal below is measured against them.
        List<Border> borders = BorderAPI.CRUD(level).map(BordersCrudFacet::all).orElseGet(List::of);
        if (borders.isEmpty()) {
            return;
        }

        AABB searchArea = new AABB(player.blockPosition()).inflate(BorderConstants.WILDLIFE_TELL_RADIUS);
        List<Animal> nearby = level.getEntitiesOfClass(Animal.class, searchArea);

        for (Animal animal : nearby) {
            BlockPos animalPos = animal.blockPosition();
            int frontierDistance = borders.stream()
                    .mapToInt(b -> BorderAPI.MATH.distanceOutside(animalPos, b.center(), b.radius()))
                    .min()
                    .orElse(0);
            if (frontierDistance <= 0) {
                // Not in the Wilds, so not sick.
                continue;
            }

            Vec3 pos = animal.position();

            // Two separate rolls. The particle goes to this player alone; the sound is heard by everyone near.
            if (RNG.nextDouble() < BorderConstants.WILDLIFE_TELL_PARTICLE_CHANCE) {
                // The Wilds' tell is poison green, clear of the boss family's amethyst purple.
                EffectsAPI.sendParticleToPlayer(
                        player, EffectsMod.POISON_DUST,
                        pos.x, pos.y + animal.getBbHeight() * 0.5, pos.z,
                        6, 0.2, 0.2, 0.2, 0.01);
            }
            if (RNG.nextDouble() < BorderConstants.WILDLIFE_TELL_SOUND_CHANCE) {
                // No cue of its own: the generic hurt sound reads as "ouch". Which sound, and how
                // often, is for playtest.
                EffectsAPI.broadcastSound(
                        level, pos.x, pos.y, pos.z,
                        SoundEvents.GENERIC_HURT, SoundSource.AMBIENT,
                        0.4f, 1.4f + RNG.nextFloat() * 0.3f);
            }
        }
    }
}
