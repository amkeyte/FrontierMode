package com.arryn.frontiermode.border;

import com.arryn.frontiermode.FrontierKeys;
import com.arryn.frontiermode.border.common.BorderMathLogic;
import com.arryn.frontiermode.border.common.BorderRules;
import com.arryn.frontiermode.border.common.bundle.BordersBundle;
import com.arryn.frontiermode.border.common.BorderMath;
import com.arryn.frontiermode.border.common.fixture.Border;
import com.arryn.frontiermode.border.common.fixture.BorderCurve;
import com.arryn.frontiermode.border.common.fixture.BorderCurveFixture;
import com.arryn.frontiermode.border.common.fixture.WildsLoopMixFixture;
import com.arryn.frontiermode.border.common.fixture.BordersCrudFacet;
import com.arryn.frontiermode.border.common.fixture.BordersFixture;
import com.arryn.frontiermode.border.common.fixture.BordersInfoFacet;
import com.arryn.frontiermode.border.common.fixture.BordersPathFacet;
import com.arryn.frontiermode.border.common.fixture.BordersRulesFacet;
import com.arryn.frontiermode.border.common.fixture.Result;
import com.arryn.frontiermode.border.common.TargetRef;
import com.arryn.frontiermode.border.common.TargetResolverRegistry;
import com.arryn.frontiermode.border.common.TargetType;
import com.arryn.frontiermode.border.common.bundle.BorderPlayerBundle;
import com.arryn.frontiermode.border.common.fixture.BorderPlayerStatus;
import com.arryn.frontiermode.border.common.fixture.BorderPlayerStatusFixture;
import com.arryn.frontiermode.core.RecordChange;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.guts.LogicalFoundation;
import com.arryn.satchel.common.jig.guts.SatchelException;
import com.arryn.satchel.common.jig.level.LevelJig;
import com.arryn.satchel.common.jig.level.LevelScope;
import com.arryn.satchel.common.jig.player.PlayerJig;
import com.arryn.satchel.common.jig.player.PlayerScope;
import com.arryn.satchel.common.util.Ids;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.player.Player;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Side-agnostic ingress API for interacting with Borders.
 *
 * <p>
 * This class is intentionally thin:
 * <ul>
 *   <li>No lifecycle logic</li>
 *   <li>No authority checks</li>
 *   <li>No Forge events</li>
 * </ul>
 *
 * <p>
 * All enforcement and validation is delegated to:
 * <ul>
 *   <li>{@link BordersFixture} and its facets</li>
 *   <li>Satchel scope / bundle infrastructure</li>
 * </ul>
 *
 * <p> If Borders are not available for a given level, a query answers {@code Optional.empty()}, an
 * empty list or 0, and a mutation returns a failed {@link Result}. {@link #bordersContaining} is
 * the exception: it throws. {@link BordersFixture} itself is never handed to another module; the
 * four facet resolvers below ({@link #PATH}, {@link #CRUD}, {@link #RULES}, {@link #INFO}) are the
 * only way outside code reaches it.
 */
public final class BorderAPI {

    private BorderAPI() {
    }

    // ---------------------------------------------------------------------
    // Internal resolution helpers
    // ---------------------------------------------------------------------

    private static LogicalFoundation foundation() {
        return Satchel.require();
    }

    /**
     * The Borders' jig. Private: it does not check {@code isReady()}, so only the resolvers in this class, which do,
     * call it.
     */
    private static LevelJig levelJig() {
        return (LevelJig)
                foundation().requireJigInfo(FrontierKeys.BORDERS_JIG).jig;
    }

    /**
     * The jig of the per-player border status. Does not check {@code isReady()}: {@link #playerStatus(Player)} and
     * {@link #resetSicknessSeverity(Player)} do that first.
     */
    public static PlayerJig playerJig() {
        return (PlayerJig)
                foundation().requireJigInfo(FrontierKeys.BORDER_PLAYER_JIG).jig;
    }

    /**
     * {@code level}'s scope. Private for the same reason as {@link #levelJig()}: building one throws while Satchel is
     * not ready.
     */
    private static LevelScope scope(Level level) {
        return new LevelScope(level);
    }

    // Levels whose last resolveFixture() found nothing ready, so the "not ready" line is logged once per stretch and
    // not on every retry: a render or tick loop asks again for as long as the answer is empty, which would fill the log
    // while a world is joined. One message covers every cause (Satchel not ready, scope not yet known, scope not
    // ready).
    private static final Map<Level, Boolean> LAST_ATTEMPT_NOT_READY = new ConcurrentHashMap<>();

    private static void logNotReadyOnce(Level level) {
        Boolean previous = LAST_ATTEMPT_NOT_READY.put(level, Boolean.TRUE);
        if (!Boolean.TRUE.equals(previous)) {
            OUT.debug("[BorderAPI] resolveFixture(): not ready yet -> Optional.empty level="
                    + level.dimension().location());
        }
    }

    /**
     * This level's {@link BordersFixture}, empty while Satchel or the level's scope is not ready. Private:
     * {@link #PATH}, {@link #CRUD}, {@link #RULES} and {@link #INFO} are the only way outside code reaches into the
     * fixture.
     */
    private static Optional<BordersFixture> resolveFixture(Level level) {
        // The isReady() gate comes before scope construction: scope(level) constructs a LevelScope
        // directly (not through LevelResolver), and LevelScope throws SatchelException.NotReady
        // rather than falling back if the world-identity token isn't bound yet.
        if (!Satchel.isReady()) {
            logNotReadyOnce(level);
            return Optional.empty();
        }

        LevelScope scope = scope(level);

        // Satchel.tryReadyScopeInfo() resolves the scope info and checks it is ready in one call.
        var infoOpt = Satchel.tryReadyScopeInfo(FrontierKeys.BORDERS_JIG, scope);

        if (infoOpt.isEmpty()) {
            logNotReadyOnce(level);
            return Optional.empty();
        }

        var info = infoOpt.get();

        // Ready now, so clear this level's mark: a later stretch of not-ready (a relog, a reconnect) logs again.
        LAST_ATTEMPT_NOT_READY.remove(level);

        try {
            Optional<BordersFixture> result =
                    levelJig()
                            .getOrCreate(scope, FrontierKeys.BORDERS_BUNDLE)
                            .get(FrontierKeys.BORDERS);

            if (result.isEmpty()) {
                OUT.debug(
                        "[BorderAPI] resolveFixture(): bundle present but Borders facet ABSENT "
                                + "level=" + level.dimension().location()
                );
            }

            return result;

        } catch (RuntimeException e) {
            throw new SatchelException.AccessFailed(
                    "Failed to resolve BordersFixture for level "
                            + level.dimension().location(),
                    e
            );
        }
    }

    /**
     * This level's {@code BordersBundle}, for the sibling fixtures ({@link BorderCurveFixture},
     * {@link WildsLoopMixFixture}) that are not part of {@link BordersFixture}. Empty while Satchel or the scope is not
     * ready, as {@link #resolveFixture(Level)} is.
     */
    private static Optional<BordersBundle> resolveBordersBundle(Level level) {
        // isReady() gate stays ahead of scope construction -- see resolveFixture()'s own comment
        // on why (LevelScope throws SatchelException.NotReady rather than falling back).
        if (!Satchel.isReady()) {
            return Optional.empty();
        }

        LevelScope scope = scope(level);

        // Satchel.tryReadyScopeInfo() resolves the scope info and checks it is ready in one call.
        var infoOpt = Satchel.tryReadyScopeInfo(FrontierKeys.BORDERS_JIG, scope);
        if (infoOpt.isEmpty()) {
            return Optional.empty();
        }

        try {
            return Optional.of(levelJig().getOrCreate(scope, FrontierKeys.BORDERS_BUNDLE));
        } catch (RuntimeException e) {
            throw new SatchelException.AccessFailed(
                    "Failed to resolve BordersBundle for level " + level.dimension().location(), e);
        }
    }

        // ---------------------------------------------------------------------
    // Facet resolvers -- the only way outside code reaches Border's state
    // ---------------------------------------------------------------------

    public static Optional<BordersPathFacet> PATH(Level level) {
        return resolveFixture(level).map(f -> f.PATH);
    }

    public static Optional<BordersCrudFacet> CRUD(Level level) {
        return resolveFixture(level).map(f -> f.CRUD);
    }

    public static Optional<BordersRulesFacet> RULES(Level level) {
        return resolveFixture(level).map(f -> f.RULES);
    }

    public static Optional<BordersInfoFacet> INFO(Level level) {
        return resolveFixture(level).map(f -> f.INFO);
    }

    /**
     * The level's intensity curves. {@link BorderCurveFixture} is a sibling fixture in the same bundle and not a facet
     * of {@link BordersFixture}.
     */
    public static Optional<BorderCurveFixture> CURVE(Level level) {
        return resolveBordersBundle(level).flatMap(BordersBundle::curve);
    }

    /** The low loop's gains as {@code level} carries them (safe on both sides). */
    public static Optional<WildsLoopMixFixture> LOOP_MIX(Level level) {
        return resolveBordersBundle(level).flatMap(BordersBundle::loopMix);
    }

    // ---------------------------------------------------------------------
    // Queries (safe on both sides)
    // ---------------------------------------------------------------------

    public static Optional<Border> border(Level level, UUID borderId) {
        return CRUD(level).flatMap(c -> c.get(borderId));
    }

    /**
     * The Border {@code curve} belongs to, for its center and radius. Empty when the Border is gone or the level is not
     * ready.
     */
    // see wiki frontiermode/architecture/border-curve § Query and mutation surface
    public static Optional<Border> borderOf(Level level, BorderCurve curve) {
        return border(level, curve.borderId());
    }

    /**
     * Every Border that contains {@code pos}. Throws {@code SatchelException.ScopeNotReady} while the level's Border
     * facet is not ready. The {@code @containing} and {@code @coord} selectors call it from a command, where the facet
     * is always ready, so not-ready there means something else is wrong and must not read as "nothing here". A caller
     * that may run before the facet is ready checks {@link #RULES} first.
     */
    public static List<Border> bordersContaining(Level level, BlockPos pos) {
        BordersRulesFacet rules = RULES(level)
                .orElseThrow(() -> new SatchelException.ScopeNotReady(
                        "bordersContaining called before BordersFixture ready "
                                + "level=" + level.dimension().location()
                                + " pos=" + pos
                ));

        return rules.containing(pos);
    }


    /**
     * {@code player}'s live {@link BorderPlayerStatus}, which {@code BorderPlayerTick} recomputes every tick. Empty
     * while Satchel or the player's scope is not ready, and for a player who has not ticked yet (just logged in or
     * respawned), which is a normal passing state and not an error.
     */
    public static Optional<BorderPlayerStatus> playerStatus(Player player) {
        if (!Satchel.isReady()) {
            return Optional.empty();
        }

        PlayerScope scope = new PlayerScope(player);

        // Satchel.tryReadyScopeInfo() resolves the scope info and checks it is ready in one call.
        var infoOpt = Satchel.tryReadyScopeInfo(FrontierKeys.BORDER_PLAYER_JIG, scope);

        if (infoOpt.isEmpty()) {
            return Optional.empty();
        }

        try {
            Optional<BorderPlayerBundle> bundle =
                    Optional.of(playerJig().getOrCreate(scope, FrontierKeys.BORDER_PLAYER_BUNDLE));

            return bundle
                    .flatMap(BorderPlayerBundle::status)
                    .map(BorderPlayerStatusFixture::status);

        } catch (RuntimeException e) {
            throw new SatchelException.AccessFailed(
                    "Failed to resolve BorderPlayerStatus for player "
                            + player.getGameProfile().getName(),
                    e
            );
        }
    }

    /**
     * Restarts {@code player}'s Frontier Sickness severity from 0. Death and respawn do not touch it, so without this
     * it would decay from wherever it stood at death and go on granting the effects at the new respawn position. See
     * {@link BorderPlayerStatusFixture#resetSicknessSeverity}.
     *
     * <p>Does nothing while Satchel or the player's scope is not ready.
     */
    public static void resetSicknessSeverity(Player player) {
        if (!Satchel.isReady()) {
            return;
        }

        PlayerScope scope = new PlayerScope(player);

        // Satchel.tryReadyScopeInfo() resolves the scope info and checks it is ready in one call.
        var infoOpt = Satchel.tryReadyScopeInfo(FrontierKeys.BORDER_PLAYER_JIG, scope);

        if (infoOpt.isEmpty()) {
            return;
        }

        playerJig().getOrCreate(scope, FrontierKeys.BORDER_PLAYER_BUNDLE)
                .status()
                .ifPresent(BorderPlayerStatusFixture::resetSicknessSeverity);
    }

    /**
     * The border {@code player}'s live {@link BorderPlayerStatus} considers nearest, resolved back
     * to a real {@link Border} in their current level. Backs {@code @relevant} in
     * {@link com.arryn.frontiermode.border.server.commands.BorderSelector}. Empty when
     * {@link #playerStatus(Player)} is, and when the level has no Border, which leaves
     * {@code nearestBorderId} null.
     */
    public static Optional<Border> getRelevant(Player player) {
        return playerStatus(player)
                .map(BorderPlayerStatus::nearestBorderId)
                .flatMap(id -> border(player.level(), id));
    }

    /**
     * The Relevant Border at {@code pos}: of the Borders that contain it, the one Border's rules pick. Empty when
     * no Border contains {@code pos}, or before the Border facet is ready.
     */
    // see wiki frontiermode/architecture/border-vocabulary § Relevance
    public static Optional<Border> getRelevant(Level level, BlockPos pos) {
        return RULES(level)
                .map(rules -> rules.containing(pos))
                .map(containing -> BorderRules.getRelevant(containing, pos));
    }

    /**
     * The ambient Difficulty at {@code pos}: the Relevant Border's layer as a difficulty rating. Empty with no
     * Relevant Border, or before the Border facet is ready.
     */
    public static OptionalInt ambientDifficultyAt(Level level, BlockPos pos) {
        Optional<List<Border>> containing = RULES(level).map(rules -> rules.containing(pos));
        if (containing.isEmpty()) {
            return OptionalInt.empty();
        }
        return BorderRules.ambientDifficultyAt(containing.get(), pos);
    }

    /** The length of a growth wave, in path positions. */
    // see wiki frontiermode/architecture/border/changes § Radius: growth in waves
    public static int waveLength() {
        return BorderRules.borderWaveLength();
    }

    /** A path position's step within its growth wave, 1 to {@link #waveLength()}; the last step closes the wave. */
    public static int waveStep(int pathPosition) {
        return BorderRules.waveStep(pathPosition);
    }

    /** The radius a Border at {@code pathPosition} is given. */
    // see wiki frontiermode/architecture/border/changes § Radius: growth in waves
    public static int radiusForPathPosition(Level level, int pathPosition) {
        return BorderRules.radiusForPathPosition(level, pathPosition);
    }

    /**
     * How far {@code pos} is past the Frontier: the least {@link MATH#distanceOutside(BlockPos, BlockPos, int)} over
     * the level's Borders. 0 means {@code pos} is not in the Wilds: it is inside or on at least one Border. A level
     * with no Borders, or none resolvable yet, answers 0 too.
     */
    // see wiki frontiermode/architecture/wilds § The distance-to-Frontier query
    public static int frontierDistanceAt(Level level, BlockPos pos) {
        List<Border> borders = CRUD(level).map(BordersCrudFacet::all).orElseGet(List::of);
        return borders.stream()
                .mapToInt(b -> MATH.distanceOutside(pos, b.center(), b.radius()))
                .min()
                .orElse(0);
    }

    /**
     * Whether the Frontier line, every stretch of Border edge that no other Border covers, lies
     * within {@code reach} blocks of {@code pos} on either side. No Borders, or none resolvable yet,
     * answer {@code false}.
     */
    // see wiki frontiermode/architecture/wilds § Near the Frontier line
    public static boolean frontierLineWithin(Level level, BlockPos pos, int reach) {
        List<Border> borders = CRUD(level).map(BordersCrudFacet::all).orElseGet(List::of);
        return BorderMath.lineWithin(borders, pos, reach);
    }

    // ---------------------------------------------------------------------
    // Mutations -- every operation that can fail returns a Result
    // ---------------------------------------------------------------------

    /**
     * Thin wrapper over {@link BordersPathFacet#grow()} -- not-ready degrades to
     * {@link Result#notReady}.
     *
     * @deprecated use {@link #grow(Level, BlockPos)}, which takes the center. This form lets
     * {@link com.arryn.frontiermode.border.common.BorderRules} choose it, and is kept for the one
     * caller with no center to give: {@code KeeperJigHandlers.onBordersScopeLoaded}, which grows a
     * level's first Border.
     */
    @Deprecated
    public static Result grow(Level level) {
        return PATH(level)
                .map(BordersPathFacet::grow)
                .orElseGet(() -> Result.notReady(
                        "Attempted to grow border but BordersFixture not available "
                                + "level=" + level.dimension().location()
                ));
    }

    /**
     * Thin wrapper over {@link BordersPathFacet#grow(BlockPos)}, with the same not-ready answer as
     * {@link #grow(Level)}. {@code KeeperKind}'s defeat handler uses it to grow a Border centered
     * on the defeated Keeper's anchor.
     */
    public static Result grow(Level level, BlockPos center) {
        return PATH(level)
                .map(path -> path.grow(center))
                .orElseGet(() -> Result.notReady(
                        "Attempted to grow border but BordersFixture not available "
                                + "level=" + level.dimension().location()
                ));
    }


    public static Result addBorder(
            Level level,
            BlockPos center,
            int radius,
            int layerIndex
    ) {
        Optional<BordersCrudFacet> crudOpt = CRUD(level);
        if (crudOpt.isEmpty()) {
            return Result.notReady(
                    "addBorder called but BordersFixture not available "
                            + "level=" + level.dimension().location()
            );
        }

        BordersCrudFacet crud = crudOpt.get();
        var proposal = crud.getProposal();
        proposal.center(center)
                .radius(radius)
                .layerIndex(layerIndex);

        return crud.applyProposal(proposal);
    }

    /**
     * Removes a Border and its curves. On success the {@link Result} carries the {@link Border} that was
     * removed. Before it removes anything it posts a {@link BorderChangeRequest}, and a refusal changes nothing
     * and answers {@link Result#validationRejected(String)}.
     */
    // see wiki frontiermode/architecture/border/changes § Change requests
    public static Result removeBorder(Level level, UUID id) {
        Optional<BordersCrudFacet> crudOpt = CRUD(level);
        if (crudOpt.isEmpty()) {
            return Result.notReady(
                    "removeBorder called but BordersFixture not available "
                            + "level=" + level.dimension().location()
            );
        }

        BordersCrudFacet crud = crudOpt.get();

        Optional<Border> existing = crud.get(id);
        if (existing.isEmpty()) {
            return Result.notFound("No such border: " + id);
        }

        Optional<String> refusal = changeRefusal(level, existing.get());
        if (refusal.isPresent()) {
            return Result.validationRejected(refusal.get());
        }

        if (crud.remove(id) != RecordChange.DONE) {
            // Cannot happen: the get() above just found it.
            return Result.notFound("No such border: " + id);
        }

        // A Border's curves go with it (border-curve.md § Deletion: explicit, not orphaned). A missing CURVE fixture
        // is no reason to fail a removal that already happened, so it is logged.
        CURVE(level).ifPresentOrElse(
                curveFixture -> curveFixture.removeForBorder(id),
                () -> OUT.warn("[Border] removeBorder(): BorderCurveFixture not available "
                        + "level=" + level.dimension().location() + " -- border " + Ids.shortId(id)
                        + " removed, but its curves (if any) were not cleaned up.")
        );

        return Result.success(existing.get());
    }

    /**
     * Posts a {@link BorderChangeRequest} for {@code border} and answers the first reason a consumer gave to refuse
     * it, empty when none did. Runs synchronously on the server thread, in the caller's call, before the removal.
     */
    private static Optional<String> changeRefusal(Level level, Border border) {
        BorderChangeRequest request = new BorderChangeRequest(level, border);
        foundation().eventBus().post(request);
        return request.refusal();
    }

    // Border's geometry for other modules, so that every touch into Border goes through this one facade. MATH is a
    // plain holder and not a resolver like PATH/CRUD/RULES/INFO, since geometry has no per-level state. BorderMath
    // itself is public only because Border's own sub-packages use it; outside Border, call MATH.

    public static final class MATH {
        private MATH() {
        }

        public static boolean isInside(Border border, BlockPos pos) {
            return BorderMath.isInside(border, pos);
        }

        public static boolean isInside(int range, BlockPos pos, BlockPos center) {
            return BorderMath.isInside(range, pos, center);
        }

        public static int distanceToSurface(Border border, BlockPos pos) {
            return BorderMath.distanceToSurface(border, pos);
        }

        /** See {@link BorderMath#distanceOutside}. */
        public static int distanceOutside(BlockPos p, BlockPos center, int radius) {
            return BorderMath.distanceOutside(p, center, radius);
        }

        public static double distanceSqToCenter(Border border, BlockPos pos) {
            return BorderMath.distanceSqToCenter(border, pos);
        }

        public static BlockPos randomPointInDisk(RandomSource rng, BlockPos center, int radius) {
            return BorderMath.randomPointInDisk(rng, center, radius);
        }

        /**
         * A random point in the ring from {@code innerRadius} to {@code outerRadius} around {@code center}, uniform by
         * area. See {@link BorderMath#randomPointInAnnulus}.
         */
        public static BlockPos randomPointInAnnulus(RandomSource rng, BlockPos center, int innerRadius, int outerRadius) {
            return BorderMath.randomPointInAnnulus(rng, center, innerRadius, outerRadius);
        }

        public static double distanceTo(BlockPos a, BlockPos b) {
            return BorderMath.distanceTo(a, b);
        }

        /** A path position's step within a growth wave of {@code waveLength}, for a caller that holds the length. */
        public static int waveStep(int pathPosition, int waveLength) {
            return BorderMathLogic.waveStep(pathPosition, waveLength);
        }

        public static Vec3 direction(BlockPos from, BlockPos to) {
            return BorderMath.direction(from, to);
        }

        public static double intensityAt(BorderCurve descriptor, double normalizedDistance) {
            return BorderMath.intensityAt(descriptor, normalizedDistance);
        }

        public static double intensityAt(Border border, BorderCurve descriptor, BlockPos point) {
            return BorderMath.intensityAt(border, descriptor, point);
        }
    }

    /**
     * Resolves {@code ref} to a live position in {@code level}. A {@link TargetRef.RawPos} answers itself; any
     * other reference goes to the {@link TargetResolverRegistry} resolver of its type, which the module that owns
     * the type registered at init. Empty means "not resolvable now": nothing registered for the type yet, or the
     * resolver has no record for the id in this level. A normal outcome, not an error.
     */
    // see wiki frontiermode/architecture/border/code-map § Navigator
    public static Optional<BlockPos> resolveTarget(Level level, TargetRef ref) {
        if (ref instanceof TargetRef.RawPos raw) {
            return Optional.of(raw.pos());
        }
        if (ref instanceof TargetRef.Boss boss) {
            return resolveByType(TargetType.BOSS, level, boss.bossId());
        }
        if (ref instanceof TargetRef.Border border) {
            return resolveByType(TargetType.BORDER, level, border.borderId());
        }
        if (ref instanceof TargetRef.Structure structure) {
            return resolveByType(TargetType.STRUCTURE, level, structure.structureId());
        }
        throw new IllegalStateException("Unhandled TargetRef variant: " + ref);
    }

    private static Optional<BlockPos> resolveByType(TargetType type, Level level, UUID id) {
        return TargetResolverRegistry.get(type).flatMap(resolver -> resolver.resolve(level, id));
    }
}
