package com.arryn.frontiermode.structure;

import com.arryn.frontiermode.FrontierRegisters;
import com.arryn.frontiermode.boss.BossAPI;
import com.arryn.frontiermode.effects.server.EffectsAPI;
import com.arryn.frontiermode.structure.common.fixture.CairnFixture;
import com.arryn.frontiermode.structure.common.fixture.CairnRecord;
import com.arryn.frontiermode.structure.common.CairnRules;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * What the Cairn's pulse looks and sounds like, and where it points. See cairn.md's "The pulse" and
 * the Cairn design page.
 *
 * <p>One stream of dust leaves the cap upward, leaning to one side, then bends in a single smooth arc -- a
 * quadratic curve, like a fountain -- into the bearing, with no kink at the top. The lean, the launch
 * height and the length after the bend are rolled fresh every trigger. <b>Secrecy:</b> only the bearing
 * direction and those three independent rolls shape the stream; the raw target coordinate, and how
 * far away it is, never reach the client, and the curve's shape never depends on that distance.
 */
public final class CairnPulse {

    private static final int DEAD_SPHERE_RADIUS = 100;

    private static final RandomSource RNG = RandomSource.create();

    private CairnPulse() {
    }

    /**
     * The pulse -- right-click and redstone both call this identical handler
     * ({@code CairnCapBlock.use}/{@code neighborChanged}). Resolves where the pulse points, then fires it.
     */
    public static void triggerPulse(Level level, BlockPos capPos) {
        if (level.isClientSide) {
            return;
        }

        Optional<CairnFixture> fixtureOpt = StructureAPI.cairnFixture(level);
        if (fixtureOpt.isEmpty()) {
            return;
        }
        CairnFixture fixture = fixtureOpt.get();

        BlockPos anchorPos = capPos.below(CairnPlacer.PILLAR_HEIGHT);
        Optional<CairnRecord> recordOpt = fixture.getByAnchor(anchorPos);
        if (recordOpt.isEmpty()) {
            return;
        }
        CairnRecord cairn = recordOpt.get();
        UUID bossId = cairn.bossId();

        BlockPos target;
        if (BossAPI.isBossAlive(level, bossId)) {
            // "Just points to what it knows" -- overwrite this Cairn's cache on a successful live read,
            // leave it untouched (and still use it) on failure. No fallback chain beyond this.
            Optional<BlockPos> liveOpt = BossAPI.resolveLivePosition(level, bossId);
            if (liveOpt.isPresent()) {
                fixture.updateLastKnownBossPos(cairn.cairnId(), liveOpt.get());
                target = liveOpt.get();
            } else {
                target = cairn.lastKnownBossPos();
            }
        } else {
            // Dead path touches no boss state at all -- re-rolled every trigger, never cached.
            target = randomPointInSphere(CairnPlacer.RNG, anchorPos, DEAD_SPHERE_RADIUS);
        }

        fire(level, capPos, target);
    }

    /** Uniform random point within a sphere of {@code radius} centered on {@code center}. */
    @SuppressWarnings("SameParameterValue")
    static BlockPos randomPointInSphere(RandomSource rng, BlockPos center, int radius) {
        double u = rng.nextDouble();
        double r = radius * Math.cbrt(u);
        double theta = rng.nextDouble() * 2.0 * Math.PI;
        double phi = Math.acos(2.0 * rng.nextDouble() - 1.0);

        double x = r * Math.sin(phi) * Math.cos(theta);
        double y = r * Math.sin(phi) * Math.sin(theta);
        double z = r * Math.cos(phi);

        return center.offset((int) Math.round(x), (int) Math.round(y), (int) Math.round(z));
    }

    /** Fires the pulse from {@code capPos} toward {@code target}'s bearing: the ping, then the stream. */
    static void fire(Level level, BlockPos capPos, BlockPos target) {
        Vec3 start = new Vec3(capPos.getX() + 0.5, capPos.getY() + 1.0, capPos.getZ() + 0.5);

        ping(level, capPos);

        double launchHeight = roll(CairnRules.launchHeightMin(), CairnRules.launchHeightMax());
        double streamLength = roll(CairnRules.streamLengthMin(), CairnRules.streamLengthMax());

        double tiltMax = CairnRules.launchTiltMax();
        double tilt = Math.toRadians(roll(-tiltMax, tiltMax));

        // Bearing from the top of an upright launch, angled fully in three dimensions. The lean leaves it as it is,
        // so the stream's last leg points the same way however it left the cap.
        Vec3 apex = start.add(0.0, launchHeight, 0.0);
        Vec3 direction = new Vec3(
                target.getX() + 0.5 - apex.x,
                target.getY() - apex.y,
                target.getZ() + 0.5 - apex.z
        ).normalize();

        for (Vec3 point : arc(start, launch(direction, tilt), launchHeight, direction, streamLength)) {
            EffectsAPI.broadcastParticle(level, FrontierRegisters.AMETHYST_PARTICLE.get(),
                    point.x, point.y, point.z, 1, 0, 0, 0, 0);
        }
    }

    /** The Cairn's voice, at its cap: a pulse opens with it, and {@link CairnChime} sounds it alone. */
    static void ping(Level level, BlockPos capPos) {
        EffectsAPI.broadcastSound(level, capPos.getX() + 0.5, capPos.getY() + 1.0, capPos.getZ() + 0.5,
                FrontierRegisters.CAIRN_PING.get(), SoundSource.BLOCKS, 0.25f * CairnRules.pingGain(),
                CairnRules.pingPitch());
    }

    /**
     * The way the stream leaves the cap: up, leaned {@code tilt} radians to one side of the bearing, positive to the
     * right of someone facing along {@code direction}. A bearing straight up or down has no sides; it leans east-west.
     */
    static Vec3 launch(Vec3 direction, double tilt) {
        Vec3 flat = new Vec3(direction.x, 0.0, direction.z);
        Vec3 side = flat.lengthSqr() < 1.0E-8
                ? new Vec3(1.0, 0.0, 0.0)
                : new Vec3(-flat.z, 0.0, flat.x).normalize();
        return side.scale(Math.sin(tilt)).add(0.0, Math.cos(tilt), 0.0);
    }

    /**
     * Points along a quadratic curve that leaves {@code start} heading along {@code launch} and arrives
     * heading along {@code direction}: control points {@code start}, {@code start + launch x launchHeight},
     * and that plus {@code direction x streamLength}. About one point per block of the control path.
     */
    static List<Vec3> arc(Vec3 start, Vec3 launch, double launchHeight, Vec3 direction, double streamLength) {
        Vec3 control = start.add(launch.scale(launchHeight));
        Vec3 end = control.add(direction.scale(streamLength));

        int steps = Math.max(1, (int) Math.ceil(launchHeight + streamLength));
        List<Vec3> points = new ArrayList<>(steps);
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / steps;
            double u = 1.0 - t;
            points.add(start.scale(u * u).add(control.scale(2.0 * u * t)).add(end.scale(t * t)));
        }
        return points;
    }

    private static double roll(double min, double max) {
        double low = Math.min(min, max);
        double high = Math.max(min, max);
        return low + RNG.nextDouble() * (high - low);
    }
}
