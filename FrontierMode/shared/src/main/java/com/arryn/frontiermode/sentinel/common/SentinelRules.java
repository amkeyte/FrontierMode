package com.arryn.frontiermode.sentinel.common;

import com.arryn.frontiermode.difficulty.server.DifficultyAPI;
import com.arryn.satchel.common.tunable.Tunable;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.player.Player;

/**
 * The Sentinels' numbers (placement, the cap for a level, heal, kill, alert and release, size, adds and the trail),
 * each a {@link Tunable} built at the read, and the calls that heal, kill, alert and release one. The conversion
 * decision that reads the numbers is {@code SentinelConversion}'s.
 */
// see wiki frontiermode/architecture/sentinels
public final class SentinelRules {

    // HurtByTargetGoal's own alert conditions: vanilla's combat rules, with no sight test.
    private static final TargetingConditions SENTINEL_ALERT_TARGETING =
            TargetingConditions.forCombat().ignoreLineOfSight().ignoreInvisibilityTesting();

    private SentinelRules() {
    }

    /**
     * The chance that a spawn right on top of the boss becomes a Sentinel. It falls with the placement intensity. Low,
     * so that Sentinels spread over the ring and don't clump, and don't fill the level's hostile spawn pool.
     */
    public static double sentinelPlacementCoefficient() {
        return new Tunable("sentinelPlacementCoefficient", 0f, 1f, 0.25f).floatValue();
    }

    /**
     * How much of the Border's radius the placement ramp covers, measured from the boss. Half, so that the ramp is
     * steep enough for a player closing in to notice: over a whole large Border it would be too thin to see, and a flat
     * chance would have no slope at all.
     */
    public static double sentinelPlacementRadiusFraction() {
        return new Tunable("sentinelPlacementRadiusFraction", 0f, 1f, 0.5f).floatValue();
    }

    /**
     * The lowest path position of the nearest Keeper at which a spawn near it may become a Sentinel. 6 is the first
     * whose Border has room for a real gradient; set it to 1 to test on an early Keeper.
     */
    // see wiki frontiermode/architecture/sentinels/conversion § The two curves and the conversion decision
    public static int sentinelFirstPathPosition() {
        return new Tunable("sentinelFirstPathPosition", 1, 1000, 6).intValue();
    }

    /**
     * The most Sentinels one level holds at once, counted over every Keeper's, with queued extra sentinels included.
     * Conversion and the daylight lift stop at it, so a Sentinel zone does not fill the level's hostile spawn pool.
     */
    public static int sentinelMaxPerLevel() {
        return new Tunable("sentinelMaxPerLevel", 1, 1000, 10).intValue();
    }

    /**
     * Heals {@code mob}, a sentinel that just joined the level, to its full maximum health. Stat scaling runs before
     * vanilla's own setup, which can raise max health without healing (a leader zombie), so the join is the first
     * point at which the final maximum is known.
     */
    public static void healSentinel(Mob mob) {
        mob.setHealth(mob.getMaxHealth());
    }

    /** How many of a defeated boss's sentinels die per tick, so their loot doesn't land in one tick. */
    public static int sentinelDefeatKillsPerTick() {
        return new Tunable("sentinelDefeatKillsPerTick", 1, 100, 5).intValue();
    }

    /**
     * Kills {@code mob}, a sentinel of a defeated boss, as a real vanilla death: ordinary drops always. With a
     * {@code credited} player it is marked as recently hurt by them first, so experience and player-only drops follow;
     * {@code null} kills it uncredited (drops, no XP).
     */
    public static void killSentinel(Mob mob, Player credited) {
        if (credited != null) {
            mob.setLastHurtByPlayer(credited);
        }
        mob.kill();
    }

    /**
     * How near a Sentinel must be to defend its boss: the horizontal half-width, in blocks, of the box around a
     * boss whose sentinels turn on a player who hits it. A flat number, not tied to the placement ring.
     */
    // see wiki frontiermode/architecture/sentinels/behavior § Defending the boss
    public static int sentinelAlertRadius() {
        return new Tunable("sentinelAlertRadius", 4, 64, 24).intValue();
    }

    /** How long, in ticks, an alerted sentinel stays on the player after the last hit on its boss. */
    public static int sentinelAlertMemoryTicks() {
        return new Tunable("sentinelAlertMemoryTicks", 20, 1200, 200).intValue();
    }

    /**
     * Turns {@code sentinel} on {@code player}, replacing any current target, unless vanilla's combat targeting rules
     * exclude the player (creative, spectator, allied). No line-of-sight check.
     *
     * @return {@link AlertOutcome#ALERTED} if the sentinel now targets {@code player}; {@link AlertOutcome#LEFT_ALONE} if
     *         it is fighting an ally or vanilla's targeting rules exclude the player
     */
    public static AlertOutcome alertSentinel(Mob sentinel, Player player) {
        // Allies come first: a Sentinel already fighting an ally is left to it, so no alert window is
        // recorded; once the ally is gone or out of sight the next hit on the boss alerts it as usual.
        if (sentinel.getTarget() != null && DifficultyAPI.isAlly(sentinel.getTarget())) {
            return AlertOutcome.LEFT_ALONE;
        }
        if (!SENTINEL_ALERT_TARGETING.test(sentinel, player)) {
            return AlertOutcome.LEFT_ALONE;
        }
        sentinel.setTarget(player);
        return AlertOutcome.ALERTED;
    }

    /**
     * An alert on {@code sentinel} lapsed: clears its target if it is still {@code player} and the sentinel can't see
     * them within its own follow range, as it never can a player in another level. One that can see them keeps the
     * target, and vanilla's own targeting and forgiveness take over; any other target is left alone.
     */
    public static void releaseSentinel(Mob sentinel, Player player) {
        if (sentinel.getTarget() != player) {
            return;
        }
        var followRange = sentinel.getAttribute(Attributes.FOLLOW_RANGE);
        double range = followRange == null ? 0.0 : followRange.getValue();
        // Same level first: after a portal, distance and sight would be measured against the
        // player's coordinates in the other dimension and can come out true.
        boolean canSee = player.level() == sentinel.level()
                && sentinel.distanceToSqr(player) <= range * range
                && sentinel.getSensing().hasLineOfSight(player);
        if (!canSee) {
            sentinel.setTarget(null);
        }
    }

    // Size and adds.
    // see wiki frontiermode/architecture/sentinels/conversion § Size and adds

    /**
     * A sentinel's uncapped target scale for its Keeper's path position:
     * {@code 1 + keeperPathPosition x sentinelScaleStep x sentinelScaleRatio}. The ratio keeps a sentinel at a fraction
     * of that growth, so the boss stays the largest thing on the field.
     */
    public static double sentinelTargetScale(int keeperPathPosition) {
        // The Sentinels' own size curve: the table that sizes Keepers is built for Keepers alone.
        double step = new Tunable("sentinelScaleStep", 0f, 1f, 0.1f).floatValue();
        double ratio = new Tunable("sentinelScaleRatio", 0f, 1f, 0.5f).floatValue();
        return 1.0 + Math.max(keeperPathPosition, 0) * step * ratio;
    }

    /** The largest scale a single sentinel takes; growth past it becomes extra sentinels instead. */
    public static double sentinelMaxScale() {
        return new Tunable("sentinelMaxScale", 1f, 5f, 1.5f).floatValue();
    }

    /** How far the fit test steps down from the ceiling toward 1.0 when the full size doesn't fit. */
    public static double sentinelFitStep() {
        return new Tunable("sentinelFitStep", 0.01f, 1f, 0.1f).floatValue();
    }

    /** How much of the scale budget one extra sentinel costs. */
    public static double sentinelAddCost() {
        return new Tunable("sentinelAddCost", 0.05f, 10f, 0.5f).floatValue();
    }

    /** The most extra sentinels one conversion queues. */
    public static int sentinelMaxAddsPerSpawn() {
        return new Tunable("sentinelMaxAddsPerSpawn", 0, 20, 3).intValue();
    }

    /** How far from its parent an extra sentinel is placed, in blocks. */
    public static int sentinelAddScatterRadius() {
        return new Tunable("sentinelAddScatterRadius", 1, 32, 4).intValue();
    }

    // The trail's four numbers. Tunables are server-only, so SentinelPresence's tick copies them into
    // SentinelFixture, the one channel from server to client for sentinels.

    /** Ticks between trail particles per sentinel. Reaches the client through the synced fixture. */
    public static int trailIntervalTicks() {
        return new Tunable("trailIntervalTicks", 1, 200, 4).intValue();
    }

    /** How long each trail particle lives, in ticks. Reaches the client through the synced fixture. */
    public static int trailLifetimeTicks() {
        return new Tunable("trailLifetimeTicks", 1, 600, 30).intValue();
    }

    /** How close to the local player a sentinel must be to leave a trail. Reaches the client through the synced fixture. */
    public static int trailRadius() {
        return new Tunable("trailRadius", 1, 128, 24).intValue();
    }

    /** How many trail particles each sentinel drops at a time, each at its own spot. Reaches the client through the synced fixture. */
    public static int trailParticleCount() {
        return new Tunable("trailParticleCount", 1, 8, 3).intValue();
    }
}
