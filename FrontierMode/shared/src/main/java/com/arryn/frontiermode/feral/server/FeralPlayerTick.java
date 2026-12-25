package com.arryn.frontiermode.feral.server;

import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.core.server.MobSpawns;
import com.arryn.frontiermode.effects.EffectsMod;
import com.arryn.frontiermode.effects.server.EffectsAPI;
import com.arryn.frontiermode.feral.common.FeralLogic;
import com.arryn.frontiermode.feral.common.FeralRules;
import com.arryn.satchel.common.jig.guts.ScopeInfo;
import com.arryn.satchel.common.jig.player.PlayerScope;
import com.arryn.satchel.common.trinket.Ticking;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;

/**
 * Feral's work for one player each tick (feral.md § How Feral hooks the game): the pack top-up and the
 * cosmetic tell. A Trinket contributed to the player host on the server, running after
 * {@link FeralPresence} (order {@code NORMAL}, presence {@code EARLY}), so it reads this tick's presence.
 * Feral keeps no jig, so nothing here is declared on one and nothing is saved.
 *
 * <p>A dead player and a spectator get neither. A dead player's {@code tickCount} stops until the respawn, so
 * a check by interval could pass on every tick, and the pack despawn never takes either of them for the
 * nearest player, so it would delete each member as it was made. A player who is flying or gliding gets the
 * tell and no new members, and neither does one too high above the ground for a spot to be near them
 * ({@link FeralPackSpawner#spawnMember}).
 *
 * <p>Both pieces are gated on {@code player.tickCount} with the modulo shape {@code
 * FrontierSickness.applySicknessEffects} uses, rather than a per-player counter field. The player's scope
 * outlives death, respawn and a dimension change and looks its player up fresh on every call, so one
 * instance serves a player for the whole login; its random source is the one field it keeps.
 */
public final class FeralPlayerTick implements Ticking {

    private final RandomSource random = RandomSource.create();

    @Override
    public void onAttach(ScopeInfo info) {
        OUT.debug("[Feral] FeralPlayerTick attached to " + info.debugName());
    }

    @Override
    public void onTickAfter(ScopeInfo info) {
        PlayerScope scope = info.scopeAs();
        ServerPlayer player = (ServerPlayer) scope.player();
        if (!player.isAlive() || player.isSpectator()) {
            return;
        }

        maintainPack(player);

        if (player.tickCount % FeralRules.tellIntervalTicks() != 0) {
            return;
        }

        ServerLevel level = player.serverLevel();
        Optional<FeralPresence> presence = FeralPresence.of(level);
        if (presence.isEmpty()) {
            return;
        }
        AABB searchArea = new AABB(player.blockPosition()).inflate(FeralRules.tellRadius());
        for (Mob mob : presence.get().mobs()) {
            if (searchArea.intersects(mob.getBoundingBox())) {
                rollTell(player, level, mob);
            }
        }
    }

    @Override
    public String describe() {
        return "Feral player tick: the pack top-up and the cosmetic tell";
    }

    /**
     * The cosmetic tell on an already-spawned Feral mob -- poison particles and hurt sounds, mirroring
     * {@code WildsTellFixture}'s Sick Wildlife tell (two independent rolls, particle targeted and sound
     * broadcast). Never touches health or combat.
     */
    private void rollTell(Player player, Level level, Mob monster) {
        Vec3 pos = monster.position();

        // Two independent rolls, same shape WildsTellFixture/BossTellFixture already use --
        // particle is targeted (only this player sees their own local tell), sound is an area
        // broadcast (anyone nearby hears it, not just this one player).
        if (random.nextDouble() < FeralRules.tellParticleChance()) {
            // The same poison-green dust as WildsTellFixture's tell.
            EffectsAPI.sendParticleToPlayer(
                    player, EffectsMod.POISON_DUST,
                    pos.x, pos.y + monster.getBbHeight() * 0.5, pos.z,
                    6, 0.2, 0.2, 0.2, 0.01);
        }
        if (random.nextDouble() < FeralRules.tellSoundChance()) {
            // The same generic hurt sound WildsTellFixture uses.
            EffectsAPI.broadcastSound(
                    level, pos.x, pos.y, pos.z,
                    SoundEvents.GENERIC_HURT, SoundSource.HOSTILE,
                    0.4f, 1.4f + random.nextFloat() * 0.3f);
        }
    }

    /**
     * While a player is in the Wilds, tops up the pack near them: counts the Feral mobs in presence within
     * {@link FeralRules#packMaintainRadius()} ({@link FeralLogic#packArea}) that are ahead of the player
     * ({@link FeralPackSpawner#countAhead}), and if there are fewer than {@link FeralRules#packTargetCount()},
     * force-spawns the shortfall in that same area with {@link FeralPackSpawner#spawnMember}, clamped to the
     * room under {@link FeralRules#maxAlivePackMembers()}. The budget counts pack members only, so ambient
     * spawns can never crowd the pack out. A no-op outside the Wilds, and for a player who is flying or gliding.
     * Runs on its own cadence ({@link FeralRules#packMaintainIntervalTicks()}), independent of the tell's.
     */
    private void maintainPack(ServerPlayer player) {
        if (player.tickCount % FeralRules.packMaintainIntervalTicks() != 0) {
            return;
        }

        // warn (never clamp) if the pack Tunables' documented relationships are broken.
        FeralRules.warnIfPackTunablesInconsistent();

        ServerLevel level = player.serverLevel();
        // On Peaceful vanilla removes each member on its first tick, so a pack would refill and flash forever.
        if (MobSpawns.refuses(level, EntityType.ZOMBIE)) {
            return;
        }
        // The pack runs along the ground underneath, where the despawn takes it for one left behind, so it would refill and
        // flash too. Flying, and not "off the ground", so a jump doesn't stop the pack.
        if (player.getAbilities().flying || player.isFallFlying()) {
            return;
        }
        if (BorderAPI.frontierDistanceAt(level, player.blockPosition()) <= 0) {
            return;
        }

        Optional<FeralPresence> presence = FeralPresence.of(level);
        if (presence.isEmpty()) {
            return;
        }

        AABB packArea = FeralLogic.packArea(player.blockPosition(), FeralRules.packMaintainRadius());
        int ahead = FeralPackSpawner.countAhead(
                presence.get().mobs(), packArea, player.position(), player.getYRot());
        if (ahead >= FeralRules.packTargetCount()) {
            return;
        }

        int room = FeralRules.maxAlivePackMembers() - presence.get().packCount();
        if (room <= 0) {
            return;
        }

        int toSpawn = Math.min(FeralRules.packTargetCount() - ahead, room);
        for (int i = 0; i < toSpawn; i++) {
            FeralPackSpawner.spawnMember(player, level, packArea, random);
        }
    }
}
