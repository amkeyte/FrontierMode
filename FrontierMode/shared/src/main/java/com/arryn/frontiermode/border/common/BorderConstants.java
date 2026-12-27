package com.arryn.frontiermode.border.common;

/**
 * Central location for numeric constants related to border gameplay: the radius and name limits, the Frontier
 * Sickness tiers and effect cadence, the ambient unease, the low loop, and the Sick Wildlife density and tell
 * numbers. The border's other numbers are in {@link BorderRules}.
 *
 * <p>The sickness thresholds and rates are starting values, open to change from play.
 */
// see wiki frontiermode/design/wilds § Open questions
public final class BorderConstants {

    private BorderConstants() {}

    // No maximum: growth never stops (border/changes.md § Radius: growth in waves).
    public static final int MIN_RADIUS = 1;

    // A bound for the UI, not a gameplay number: the longest name in BorderRules.DEFAULT_BORDER_NAMES is 11 letters
    // (border/changes.md § Proposal identity and validation).
    public static final int MAX_DISPLAY_NAME_LENGTH = 32;

    // ------------------------------------------------------------------
    // Frontier Sickness severity -- see FrontierSicknessLogic.severityTarget/climbSeverity.
    // ------------------------------------------------------------------

    /** Severity target = frontierDistance * this. 1.0 is roughly 1 severity per block. */
    public static final double SICKNESS_TARGET_SCALE = 1.0;

    /**
     * Fraction of the remaining gap to the target closed per tick -- small, so a quick dash past
     * the edge to scout stays cheap and only staying out climbs toward the target. At 0.01 a tick,
     * severity closes about two-thirds of the gap to a fixed target in five and a half seconds.
     */
    public static final double SICKNESS_CLIMB_RATE = 0.01;

    // Effect tiers: the severity each starts at. Additive, so a higher tier keeps every lower tier's effects.
    // Weakness shows up first, and nausea sits in the last tier with blindness and the damage.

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
    public static final double WILDS_UNEASE_VOLUME_MIN = 0.45;
    public static final double WILDS_UNEASE_VOLUME_MAX = 1.0;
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
     * How often (in ticks) an active tier's effects get refreshed on the afflicted player. There is no
     * need to touch the {@code MobEffectInstance}s every tick.
     */
    public static final int SICKNESS_EFFECT_REFRESH_INTERVAL_TICKS = 20;

    /**
     * How long each refreshed effect is granted for, in ticks, with a random extra of up to
     * {@link #SICKNESS_EFFECT_JITTER_TICKS}, so that each effect runs down and clears on its own. Short on purpose:
     * once a tier stops being refreshed, what was last granted is all that is left to run out.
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

    /** How often, in ticks, the cosmetic tell rolls for each player. */
    public static final int WILDLIFE_TELL_INTERVAL_TICKS = 20;

    /** Radius (blocks) around a player the cosmetic tell searches for passive mobs. */
    public static final double WILDLIFE_TELL_RADIUS = 16.0;

    /** Independent per-mob roll chance (per tell interval) for the particle and the sound. */
    public static final double WILDLIFE_TELL_PARTICLE_CHANCE = 0.5;
    public static final double WILDLIFE_TELL_SOUND_CHANCE = 0.15;
}
