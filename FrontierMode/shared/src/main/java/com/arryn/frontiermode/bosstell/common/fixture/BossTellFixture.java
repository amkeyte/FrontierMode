package com.arryn.frontiermode.bosstell.common.fixture;

import com.arryn.frontiermode.FrontierRegisters;
import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.border.common.fixture.Border;
import com.arryn.frontiermode.border.common.fixture.BorderCurve;
import com.arryn.frontiermode.border.common.fixture.BorderCurveFixture;
import com.arryn.frontiermode.border.common.fixture.Shape;
import com.arryn.frontiermode.boss.BossAPI;
import com.arryn.frontiermode.boss.common.fixture.BossFixture;
import com.arryn.frontiermode.boss.common.fixture.BossRecord;
import com.arryn.frontiermode.bosstell.common.bundle.TellBundle;
import com.arryn.frontiermode.effects.server.EffectsAPI;
import com.arryn.frontiermode.keeper.KeeperAPI;
import com.arryn.frontiermode.keeper.common.fixture.KeeperFixture;
import com.arryn.frontiermode.keeper.common.fixture.KeeperRecord;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.fixture.SatchelFixture;
import com.arryn.satchel.common.tunable.Tunable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The environmental tells: the smoke and the sounds that say a living Keeper is near. In {@link TellBundle} on
 * {@code TELL_JIG}, on the server only.
 *
 * <p>Every {@link BossTellFixture#tellTickInterval()} ticks, each player in the level is matched with the nearest
 * living boss that has a position and whose Keeper record names a Border. The intensity is the Border's {@code "tell"}
 * {@link BorderCurve} read at the player's distance from that boss, as a fraction of the Border's radius. It sets how
 * many puffs of smoke appear around the player and, in a roll of its own, whether one of the tell sounds plays. Nobody
 * is attuned to anything: it is always the nearest boss now.
 */
// see wiki frontiermode/architecture/discovery-systems § Environmental Tells
public final class BossTellFixture extends SatchelFixture {

    /**
     * Gives the Border {@code borderId} its {@code "tell"} {@link BorderCurve} (LOG shape, steepness 1.0) if it has
     * none, so a second call changes nothing. {@code BossTellConsumers} calls it when a Keeper is created for a Border.
     */
    public static void createTellCurveIfAbsent(Level level, UUID borderId) {
        BorderAPI.CURVE(level).ifPresent(curves -> {
            if (curves.forBorder(borderId, "tell").isEmpty()) {
                curves.create(borderId, "tell", Shape.LOG, 1.0);
            }
        });
    }


    // One random source for every level's fixture. Not saved.
    private static final RandomSource RNG = RandomSource.create();

    // The tell sounds (FrontierRegisters.BOSS_TELL_1 to 5), in the order a boss plays them. The clips must stay mono:
    // the game does not place a stereo sound in the world, so it would have no direction and no falloff.
    // Filled at the first use and not as the class loads, when the registry behind the suppliers may not be filled yet.
    private static List<SoundEvent> tellSounds;

    private static List<SoundEvent> tellSounds() {
        if (tellSounds == null) {
            tellSounds = List.of(
                    FrontierRegisters.BOSS_TELL_1.get(),
                    FrontierRegisters.BOSS_TELL_2.get(),
                    FrontierRegisters.BOSS_TELL_3.get(),
                    FrontierRegisters.BOSS_TELL_4.get(),
                    FrontierRegisters.BOSS_TELL_5.get()
            );
        }
        return tellSounds;
    }

    // For each boss, which of tellSounds() plays next, and the game time it last played one, for
    // tellSoundCooldownTicks(). Neither is saved, so after a restart a boss begins at the first clip with no cooldown.
    // An entry stays until then: one for each boss that has played a sound.
    private final Map<UUID, Integer> tellSoundRotation = new HashMap<>();
    private final Map<UUID, Long> lastTellSoundTick = new HashMap<>();

    // A sound plays only within this fraction of the Border's radius from the boss.
    private static final double SOUND_MAX_NORMALIZED_DISTANCE = 0.3;
    // Inner radius (blocks) excluded around the player, so puffs never spawn on top of them.
    private static final int PARTICLE_INNER_SPREAD = 2;

    // The most puffs that one pass makes for a player: standing on the boss, with tellParticleCoefficient at 1. The
    // count follows the intensity (see runTellsForPlayers), so the smoke thickens as the player closes in. Each puff
    // has a point of its own, so the tell reads as an aura and not as one blob.
    private static final int PARTICLE_MAX_BURSTS = 24;
    // Radius (blocks) around the player that the puffs are scattered in: inside the 32 blocks or so that a client draws
    // particles at, so every puff can be seen.
    private static final int PARTICLE_PLAYER_RADIUS = 16;
    // Particles in one puff.
    private static final int PARTICLE_COUNT = 8;
    // How far (blocks) the particles of one puff scatter: wide enough across to read as a drift of smoke and not a dot
    // on a block, and less upward, so that it hugs the ground.
    private static final double PARTICLE_OFFSET_XZ = 0.9;
    private static final double PARTICLE_OFFSET_Y = 0.4;

    // Ticks since the last pass. Not saved: a restart only puts the next pass off.
    private int tickCounter = 0;

    /**
     * Makes {@code bursts} puffs of smoke at random points around {@code center}, where the receiving player stands,
     * each on the ground by its own heightmap read.
     *
     * <p>Around the player and not the boss: a ring around the boss that grew with the Border would put most puffs out
     * of the client's view. What says that the boss is near is how many there are, which the caller takes from the
     * intensity, and not where they are.
     */
    private static void spawnTellParticle(Level level, Player player, BlockPos center, int bursts) {
        for (int i = 0; i < bursts; i++) {
            // A point spread evenly over the ring from PARTICLE_INNER_SPREAD to PARTICLE_PLAYER_RADIUS around the
            // player.
            double innerSq = (double) PARTICLE_INNER_SPREAD * PARTICLE_INNER_SPREAD;
            double outerSq = (double) PARTICLE_PLAYER_RADIUS * PARTICLE_PLAYER_RADIUS;
            double r = Math.sqrt(innerSq + (outerSq - innerSq) * RNG.nextDouble());
            double angle = RNG.nextDouble() * Math.PI * 2.0;
            BlockPos scatter = center.offset((int) Math.round(Math.cos(angle) * r), 0, (int) Math.round(Math.sin(angle) * r));
            BlockPos groundPos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(scatter.getX(), 0, scatter.getZ()));
            // Only this player sees it. A random spot inside the block, so that puffs on one block don't pile up on its
            // center.
            EffectsAPI.sendParticleToPlayer(player, ParticleTypes.SMOKE,
                    groundPos.getX() + RNG.nextDouble(), groundPos.getY() + 0.3, groundPos.getZ() + RNG.nextDouble(),
                    PARTICLE_COUNT, PARTICLE_OFFSET_XZ, PARTICLE_OFFSET_Y, PARTICLE_OFFSET_XZ, 0.01);
        }
    }

    // ------------------------------------------------------------------
    // Lifecycle
    // ------------------------------------------------------------------

    @Override
    public void onJigTick() {
        Satchel.requireServer();
        TellBundle bundle = getBundle();
        @SuppressWarnings("resource") Level level = bundle.level();
        BossAPI.bosses(level).ifPresent(boss ->
                BorderAPI.CURVE(level).ifPresent(curves -> tick(level, boss, curves)));
    }

    // ------------------------------------------------------------------
    // the tell numbers, Tunable-backed and constructed inside their own accessors
    // ------------------------------------------------------------------

    /** Server ticks between two tell passes. 20 is one second. */
    private static int tellTickInterval() {
        return new Tunable("tellTickInterval", 1, 200, 20).intValue();
    }

    /**
     * How thick the smoke is: the intensity (1.0 on the boss, 0.0 a Border's radius away) times this times
     * {@link #PARTICLE_MAX_BURSTS} is the expected number of puffs in a pass.
     */
    private static double tellParticleCoefficient() {
        return new Tunable("tellParticleCoefficient", 0f, 1f, 0.7f).floatValue();
    }

    /**
     * The chance that a pass plays a sound for a player standing on the boss, falling with the intensity. A roll of its
     * own beside the particles, and rarer than they are by design.
     */
    private static double tellSoundCoefficient() {
        return new Tunable("tellSoundCoefficient", 0f, 1f, 0.05f).floatValue();
    }

    /**
     * The least time, in ticks, between two tell sounds of one boss, whichever players they play for. A clip runs for
     * half a minute or so, and without this another roll a second later, for the same player or for another near the
     * same boss, would start one over it. 600 is 30 seconds.
     */
    private static int tellSoundCooldownTicks() {
        return new Tunable("tellSoundCooldownTicks", 0, 6000, 600).intValue();
    }

    /** Gain of the tell sound. */
    // see wiki frontiermode/architecture/effects § Sound gain
    private static float tellSoundGain() {
        return new Tunable("tellSoundGain", 0f, 4f, 2.0f).floatValue();
    }

    private void tick(Level level, BossFixture bossFixture, BorderCurveFixture curveFixture) {
        Satchel.requireServer();

        // One pass each tellTickInterval() ticks.
        tickCounter++;
        int interval = tellTickInterval();
        if (tickCounter < interval) {
            return;
        }
        tickCounter = 0;

        runTellsForPlayers(level, bossFixture, curveFixture);
    }

    // ------------------------------------------------------------------
    // Tell pass
    // ------------------------------------------------------------------

    private void runTellsForPlayers(Level level, BossFixture bossFixture, BorderCurveFixture curveFixture) {

        Optional<KeeperFixture> keepersOpt = KeeperAPI.keepers(level);
        if (keepersOpt.isEmpty()) {
            return;
        }
        KeeperFixture keepers = keepersOpt.get();

        // Only a living boss that has a position, and whose Keeper record names a Border.
        List<BossRecord> candidates = bossFixture.all().stream()
                .filter(r -> r.alive() && r.positioned()
                        && keepers.get(r.bossId()).flatMap(KeeperRecord::borderId).isPresent())
                .toList();

        if (candidates.isEmpty()) {
            return;
        }

        var crudOpt = BorderAPI.CRUD(level);
        if (crudOpt.isEmpty()) {
            return;
        }
        var crud = crudOpt.get();

        double particleCoeff = tellParticleCoefficient();
        double soundCoeff = tellSoundCoefficient();

        for (Player player : level.players()) {
            BlockPos playerPos = player.blockPosition();

            // The candidate nearest to this player now.
            BossRecord nearest = null;
            double nearestDistSq = Double.MAX_VALUE;
            for (BossRecord r : candidates) {
                double distSq = r.position().distSqr(playerPos);
                if (distSq < nearestDistSq) {
                    nearestDistSq = distSq;
                    nearest = r;
                }
            }
            if (nearest == null) {
                continue;
            }

            UUID borderId = keepers.get(nearest.bossId()).flatMap(KeeperRecord::borderId)
                    .orElseThrow(); // present by construction of `candidates`

            // Resolve border and tell curve.
            Optional<Border> borderOpt = crud.get(borderId);
            if (borderOpt.isEmpty()) {
                continue;
            }
            Optional<BorderCurve> curveOpt = curveFixture.forBorder(borderId, "tell");
            if (curveOpt.isEmpty()) {
                continue;
            }

            // Intensity: 0.0 a Border's radius away from the boss, 1.0 standing on it. The distance is to the boss's
            // own position and not to the Border's center, because a Keeper stands out toward its Border's edge:
            // measured from the center, a player on its pad would read as far away.
            double normalizedDistance = BorderAPI.MATH.distanceTo(nearest.position(), playerPos) / borderOpt.get().radius();
            double intensity = BorderAPI.MATH.intensityAt(curveOpt.get(), normalizedDistance);
            if (intensity <= 0.0) {
                continue;
            }

            // Particles: the expected number of puffs follows the intensity. The fraction left over is rolled, so a low
            // intensity still makes one sometimes and never rounds to nothing.
            double expectedBursts = intensity * particleCoeff * PARTICLE_MAX_BURSTS;
            int bursts = (int) expectedBursts;
            if (RNG.nextDouble() < expectedBursts - bursts) {
                bursts++;
            }
            if (bursts > 0) {
                spawnTellParticle(level, player, playerPos, bursts);
            }
            // The sound has a roll of its own. It plays where the player stands, so distance counts only here: without
            // the limit a boss would be heard from across its whole Border.
            if (normalizedDistance <= SOUND_MAX_NORMALIZED_DISTANCE
                    && RNG.nextDouble() < intensity * soundCoeff) {
                // One sound of a boss at a time, see tellSoundCooldownTicks(). A roll that passes too early plays
                // nothing, and the next clip keeps its turn.
                UUID tellBossId = nearest.bossId();
                long nowTick = level.getGameTime();
                long readyAtTick = lastTellSoundTick.getOrDefault(tellBossId, Long.MIN_VALUE)
                        + tellSoundCooldownTicks();

                if (nowTick >= readyAtTick) {
                    List<SoundEvent> tellSounds = tellSounds();
                    int soundIndex = tellSoundRotation.getOrDefault(tellBossId, 0);
                    SoundEvent tellSound = tellSounds.get(soundIndex);

                    // Everyone nearby hears it.
                    EffectsAPI.broadcastSound(level, player.getX(), player.getY(), player.getZ(), tellSound, SoundSource.AMBIENT, 0.3f * tellSoundGain(), 0.8f + RNG.nextFloat() * 0.4f);

                    lastTellSoundTick.put(tellBossId, nowTick);
                    tellSoundRotation.put(tellBossId, (soundIndex + 1) % tellSounds.size());
                }
            }
        }
    }
}
