package com.arryn.frontiermode.border.server;

import com.arryn.frontiermode.FrontierRegisters;
import com.arryn.frontiermode.core.FrontierIds;
import com.arryn.frontiermode.border.common.fixture.BorderPlayerStatus;
import com.arryn.frontiermode.border.common.BorderConstants;
import com.arryn.frontiermode.border.common.BorderRules;
import com.arryn.frontiermode.border.common.FrontierSicknessLogic;
import com.arryn.frontiermode.effects.server.EffectsAPI;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Frontier Sickness on a player: the Entry Cue played on crossing out of the Frontier, the ambient unease heard in
 * the Wilds, the climbing tiered effects, and the clear on respawn. All of them read off the
 * {@link BorderPlayerStatus} the player's tick already computed, so none adds a second pass over the border
 * list. The debug switch, {@link SicknessSwitch}, turns off the effects and neither sound. Server side only.
 */
public final class FrontierSickness {

    // The mode's own damage type, so a death to the sickness has its own line and is never taken for a potion.
    private static final ResourceKey<DamageType> SICKNESS_DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, FrontierIds.of("frontier_sickness"));

    // What the top tier's hit deals: the same as Instant Damage I.
    private static final float SICKNESS_HIT = 6.0F;

    private FrontierSickness() {
    }

    /**
     * Entry Cue (an edge-triggered bass drop, two sounds sent to {@code player} only) and the climbing debuff (tiered
     * vanilla {@link MobEffectInstance}s, refreshed on a short cadence and otherwise left to run out once no longer
     * refreshed, so each clears on its own; see {@link BorderConstants}). The top tier also hurts the player at
     * each refresh.
     */
    public static void onTick(ServerPlayer player, BorderPlayerStatus previous, BorderPlayerStatus next) {
        boolean crossed = crossedOut(previous, next);
        if (crossed) {
            playEntryCue(player, FrontierRegisters.ENTRY_CUE.get(), BorderRules.entryCueGain());
            playEntryCue(player, FrontierRegisters.ENTRY_CUE_HEAD.get(), BorderRules.entryCueHeadGain());
        }

        // The cue marks the crossing, and the unease follows it: they never share a tick.
        if (!crossed) {
            playUnease(player, next);
        }

        applySicknessEffects(player, next.sicknessSeverity());
    }

    // One of the Entry Cue's two sounds, already tuned, so full speed. Both are sent at the spot where the player
    // stands: entry_cue is mono and stays there, while entry_cue_head is stereo, which the game does not place in the
    // world, so it stays with the player.
    private static void playEntryCue(ServerPlayer player, SoundEvent sound, float gain) {
        EffectsAPI.sendSoundToPlayer(player, sound, SoundSource.AMBIENT,
                player.getX(), player.getY(), player.getZ(), 0.4f * gain, 1.0f);
    }

    // One roll every interval for a player past the Frontier; the clip comes from a little way off, at the player's
    // height, and only they hear it (architecture/wilds.md § Ambient unease). No roll for a dead player, whose
    // tickCount stops until the respawn, so the interval could pass on every tick. No roll with the head under water or
    // while flying, gliding or in creative flight: footsteps and creatures in the air do not fit. A jump or a fall is
    // not flying, so the ground is not asked. A clip already playing runs to its end.
    private static void playUnease(ServerPlayer player, BorderPlayerStatus status) {
        if (status.frontierDistance() <= 0 || player.tickCount % BorderConstants.WILDS_UNEASE_INTERVAL_TICKS != 0) {
            return;
        }
        if (!player.isAlive() || player.isUnderWater() || player.isFallFlying() || player.getAbilities().flying) {
            return;
        }
        double severity = status.sicknessSeverity();
        RandomSource random = player.getRandom();
        if (random.nextDouble() >= FrontierSicknessLogic.uneaseChance(severity)) {
            return;
        }
        double angle = random.nextDouble() * Math.PI * 2.0;
        float pitch = BorderConstants.WILDS_UNEASE_PITCH_MIN + random.nextFloat()
                * (BorderConstants.WILDS_UNEASE_PITCH_MAX - BorderConstants.WILDS_UNEASE_PITCH_MIN);
        EffectsAPI.sendSoundToPlayer(player, FrontierRegisters.WILDS_UNEASE.get(), SoundSource.AMBIENT,
                player.getX() + Math.cos(angle) * BorderConstants.WILDS_UNEASE_DISTANCE, player.getY(),
                player.getZ() + Math.sin(angle) * BorderConstants.WILDS_UNEASE_DISTANCE,
                (float) FrontierSicknessLogic.uneaseVolume(severity) * BorderRules.uneaseGain(), pitch);
    }

    /**
     * Whether this tick carried the player out of the Frontier into the Wilds: the Entry Cue's transition. With no
     * previous status, a first tick outside counts.
     */
    static boolean crossedOut(BorderPlayerStatus previous, BorderPlayerStatus next) {
        boolean wasOutside = previous != null && previous.frontierDistance() > 0;
        return next.frontierDistance() > 0 && !wasOutside;
    }

    private static void applySicknessEffects(ServerPlayer player, double severity) {
        if (severity < BorderConstants.SICKNESS_TIER_1_WEAKNESS) {
            // Below every tier: nothing to (re)apply. Whatever was granted runs down on its own duration.
            return;
        }

        // Cadence-gated: the tick runs every tick, but the effects only need refreshing every
        // BorderConstants.SICKNESS_EFFECT_REFRESH_INTERVAL_TICKS.
        if (player.tickCount % BorderConstants.SICKNESS_EFFECT_REFRESH_INTERVAL_TICKS != 0) {
            return;
        }

        // Read at refresh time only, off the Overworld's scope. Turning the switch off stops future refreshes;
        // whatever is already granted runs down on its own duration, with no instant clear.
        if (!SicknessSwitch.isOn(player.server)) {
            return;
        }

        int duration = BorderConstants.SICKNESS_EFFECT_BASE_DURATION_TICKS
                + player.getRandom().nextInt(BorderConstants.SICKNESS_EFFECT_JITTER_TICKS + 1);

        // Additive tiers: a higher tier keeps every lower tier's effects too. Weakness is the earliest tell and
        // nausea the last. Amplifier 0 throughout; whether severity should scale
        // the amplifier is a playtest question.
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, duration, 0, false, true));

        if (severity >= BorderConstants.SICKNESS_TIER_2_FATIGUE) {
            player.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, duration, 0, false, true));
        }
        if (severity >= BorderConstants.SICKNESS_TIER_3_HUNGER_SLOWNESS) {
            player.addEffect(new MobEffectInstance(MobEffects.HUNGER, duration, 0, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, duration, 0, false, true));
        }
        if (severity >= BorderConstants.SICKNESS_TIER_4_BLINDNESS_DAMAGE_NAUSEA) {
            player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, duration, 0, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, duration, 0, false, true));
            // Last, so every effect is on before a hit that may kill.
            player.hurt(sicknessSource(player.level()), SICKNESS_HIT);
        }
    }

    // The sickness has no attacker, so the source holds the damage type alone.
    private static DamageSource sicknessSource(Level level) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(SICKNESS_DAMAGE));
    }

    /**
     * Clears the six lingering effects on respawn. Vanilla's death-respawn already drops active effects, so this
     * is an explicit guarantee rather than a reliance on that, and it matters for a player whose respawn point
     * is still in the Wilds, who would otherwise have the effects re-granted within one refresh interval. The
     * severity reset ({@code BorderAPI.resetSicknessSeverity}) is the other half: it restarts the climb that
     * drives the re-application. The top tier's hit is not an effect, so there is nothing of it to remove.
     * Removes unconditionally, whether or not sickness is enabled and whatever severity the new status computes.
     */
    public static void clearOnRespawn(Player player) {
        player.removeEffect(MobEffects.WEAKNESS);
        player.removeEffect(MobEffects.DIG_SLOWDOWN);
        player.removeEffect(MobEffects.HUNGER);
        player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        player.removeEffect(MobEffects.BLINDNESS);
        player.removeEffect(MobEffects.CONFUSION);
    }
}
