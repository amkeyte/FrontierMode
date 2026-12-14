package com.arryn.frontiermode.border.common;

/**
 * Central location for numeric constants related to border gameplay: the radius and name limits, and the Frontier
 * Sickness tiers, effect cadence and Sick Wildlife density and tell numbers. The border's other numbers are in
 * {@link BorderRules}.
 *
 * <p>Frontier Sickness thresholds and climb/decay rates are baselines, not tuned against play --
 * wiki/frontiermode/design/wilds.md's "Open questions" section leaves exact thresholds and climb/decay rates to Lead
 * Dev to pick and playtest against.
 */
public final class BorderConstants {

    private BorderConstants() {}

    // No maximum: growth continues indefinitely (border.md § Radius: growth in waves).
    public static final int MIN_RADIUS = 1;

    // a UI-sane bound, not a gameplay number -- 32 comfortably covers the longest
    // existing default name in BorderRules.DEFAULT_BORDER_NAMES ("Shadowmere") with
    // headroom. See border.md's "Proposal identity and validation" section.
    public static final int MAX_DISPLAY_NAME_LENGTH = 32;

    // ------------------------------------------------------------------
    // Frontier Sickness severity -- see FrontierSicknessLogic.severityTarget/climbSeverity.
    // ------------------------------------------------------------------

    /** Severity target = frontierDistance * this. 1.0 is roughly 1 severity per block. */
    public static final double SICKNESS_TARGET_SCALE = 1.0;

    /**
     * Fraction of the remaining gap to the target closed per tick -- small, so a quick dash past
     * the edge to scout stays cheap and only camping actually climbs toward the target, per the
     * design page's own framing. At 0.01/tick (20 ticks/sec), severity closes roughly two-thirds
     * of the gap to a fixed target in about 3-4 real seconds -- a starting point, not tuned.
     */
    public static final double SICKNESS_CLIMB_RATE = 0.01;

    // ------------------------------------------------------------------
    // Effect tiers -- illustrative, non-binding sketch from
    // wiki/frontiermode/design/wilds.md#frontier-sickness, turned into concrete severity
    // breakpoints. Each tier is additive (a higher tier keeps every lower tier's effects too).
    // Differs from that page's sketch in order: weakness shows up first, and nausea sits in the
    // last tier alongside blindness/damage.
    // ------------------------------------------------------------------

    public static final double SICKNESS_TIER_1_WEAKNESS = 10.0;
    public static final double SICKNESS_TIER_2_FATIGUE = 30.0;
    public static final double SICKNESS_TIER_3_HUNGER_SLOWNESS = 60.0;
    public static final double SICKNESS_TIER_4_BLINDNESS_DAMAGE_NAUSEA = 100.0;

    // ------------------------------------------------------------------
    // Ambient unease (wiki wilds.md § Ambient unease): a roll every interval for a player in the Wilds, its chance and
    // volume following the sickness from the first number, with none, to the second, at the tier where it hurts.
    // ------------------------------------------------------------------

    public static final int WILDS_UNEASE_INTERVAL_TICKS = 350;
    public static final double WILDS_UNEASE_CHANCE_MIN = 0.3;
    public static final double WILDS_UNEASE_CHANCE_MAX = 0.9;
    public static final double WILDS_UNEASE_VOLUME_MIN = 0.25;
    public static final double WILDS_UNEASE_VOLUME_MAX = 0.85;
    public static final float WILDS_UNEASE_PITCH_MIN = 0.9F;
    public static final float WILDS_UNEASE_PITCH_MAX = 1.1F;
    /** How far from the player, in blocks, a clip is placed. */
    public static final double WILDS_UNEASE_DISTANCE = 6.0;

    // ------------------------------------------------------------------
    // The low loop (wiki wilds.md § The low loop): its volume follows the distance past the Frontier, on the client.
    // ------------------------------------------------------------------

    /** The least the swell is once past the Frontier. */
    public static final double WILDS_LOOP_FLOOR = 0.3;
    /** How many blocks past the Frontier the swell is full. */
    public static final double WILDS_LOOP_FULL_DISTANCE = 30.0;
    /** Ticks for a full fade, of one loop into another and of the swell toward the distance. */
    public static final int WILDS_LOOP_FADE_TICKS = 40;
    /** Ticks from any swell to silence once back inside the Frontier. */
    public static final int WILDS_LOOP_HOME_TICKS = 60;
    /** More than this many blocks under the surface, with no sky light, is underground. */
    public static final int WILDS_LOOP_CAVE_DEPTH = 8;
    /** A biome colder than this is snowy land. */
    public static final float WILDS_LOOP_SNOW_TEMPERATURE = 0.15F;

    /**
     * How often (in ticks) an active tier's effects get refreshed on the afflicted player.
     * Matches {@code BossTellFixture}'s {@code tellTickInterval} cadence-gate shape -- no need to touch
     * {@code MobEffectInstance}s every single tick.
     */
    public static final int SICKNESS_EFFECT_REFRESH_INTERVAL_TICKS = 20;

    /**
     * Base duration (ticks) granted to each refreshed effect instance, plus a jitter range added
     * on top -- "each active effect runs down and clears independently, after its own short
     * randomized delay" (design page). Deliberately short: once a tier stops being refreshed
     * (severity has decayed below it), the last-granted duration is what actually runs out, so
     * "short" here is what makes the independent per-effect clearing feel prompt rather than
     * lingering.
     */
    public static final int SICKNESS_EFFECT_BASE_DURATION_TICKS = 100; // 5s
    public static final int SICKNESS_EFFECT_JITTER_TICKS = 40; // up to +2s

    // ------------------------------------------------------------------
    // Sick Wildlife -- density multiplier (FrontierSicknessLogic.wildlifeDensityMultiplier) and
    // the cosmetic tell (particle/sound roll on nearby passive mobs).
    // ------------------------------------------------------------------

    /** Distance (blocks) at which the density boost is already ~63% of the way to its max. */
    public static final double WILDLIFE_DENSITY_FALLOFF_DISTANCE = 15.0;

    /** Flat multiplier the density boost saturates toward far past the Frontier edge. */
    public static final double WILDLIFE_DENSITY_MAX_MULTIPLIER = 2.0;

    /** How often (ticks) the cosmetic tell rolls per player -- mirrors tellTickInterval(). */
    public static final int WILDLIFE_TELL_INTERVAL_TICKS = 20;

    /** Radius (blocks) around a player the cosmetic tell searches for passive mobs. */
    public static final double WILDLIFE_TELL_RADIUS = 16.0;

    /** Independent per-mob roll chance (per tell interval) for the particle and the sound. */
    public static final double WILDLIFE_TELL_PARTICLE_CHANCE = 0.5;
    public static final double WILDLIFE_TELL_SOUND_CHANCE = 0.15;
}
