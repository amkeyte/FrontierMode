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
import com.arryn.frontiermode.border.common.fixture.BorderPregenFixture;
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
 * <p>
 * If Borders are not available for a given level, query methods degrade to {@code Optional.empty()}
 * / an empty list, and mutating methods return a failed {@link Result} -- see each method's own
 * doc. {@link BordersFixture} itself is never handed to another module; the four facet resolvers
 * below ({@link #PATH}, {@link #CRUD}, {@link #RULES}, {@link #INFO}) are the only way anything
 * outside {@code border.common.fixture} reaches Border's state.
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
     * Internal helper backing {@link #resolveFixture(Level)}/{@link #resolveBordersBundle(Level)}
     * below. Private: it does not check {@code isReady()}, so only the resolvers in this class,
     * which gate on it themselves, call it.
     */
    private static LevelJig levelJig() {
        return (LevelJig)
                foundation().requireJigInfo(FrontierKeys.BORDERS_JIG).jig;
    }

    /**
     * the {@code PlayerJig} analogue of {@link #levelJig()} above -- backs
     * {@link #playerStatus(Player)}/{@link #getRelevant(Player)} below.
     */
    public static PlayerJig playerJig() {
        return (PlayerJig)
                foundation().requireJigInfo(FrontierKeys.BORDER_PLAYER_JIG).jig;
    }

    /**
     * Internal helper backing {@link #resolveFixture(Level)}/{@link #resolveBordersBundle(Level)}
     * below -- constructs a fresh {@link LevelScope} for {@code level}. Private for the same
     * reason as {@link #levelJig()} above: it does not check {@code isReady()}.
     */
    private static LevelScope scope(Level level) {
        return new LevelScope(level);
    }

    // Edge-triggered "not ready" logging for resolveFixture() below -- same shape
    // BossInfoFacet.lastReportedMismatch already uses. A caller on a render or tick loop asks
    // again for as long as this keeps returning empty, so logging every attempt at DEBUG level
    // would spam identical lines through the pre-ready window on world join. Tracks whether the last
    // attempt for this level was "not ready", so this only logs on the true -> false -> true
    // transition, not every retry.
    // One message covers every not-ready cause (Satchel not ready, scope not yet known, scope
    // not ready): the dedup is what matters, not the reason text.
    private static final Map<Level, Boolean> LAST_ATTEMPT_NOT_READY = new ConcurrentHashMap<>();

    private static void logNotReadyOnce(Level level) {
        Boolean previous = LAST_ATTEMPT_NOT_READY.put(level, Boolean.TRUE);
        if (!Boolean.TRUE.equals(previous)) {
            OUT.debug("[BorderAPI] resolveFixture(): not ready yet -> Optional.empty level="
                    + level.dimension().location());
        }
    }

    /**
     * resolves this level's {@link BordersFixture} -- kept private. {@link #PATH}/
     * {@link #CRUD}/{@link #RULES}/{@link #INFO} below are the only way outside code reaches into
     * it; the fixture type itself never crosses this method's boundary as a return value.
     * Same "standby, don't crash" contract -- falls through to
     * {@code Optional.empty()} rather than throwing whenever Satchel or this scope isn't ready.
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

        // Past the not-ready gate -- clear this level's tracked state so a future stretch of
        // not-ready (a relog, a reconnect) logs fresh instead of being silently deduped against a
        // stale flag from before this success.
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
     * resolves this level's {@code BordersBundle} itself, for the sibling fixtures
     * ({@link BorderCurveFixture}, {@code BorderPregenFixture}) that aren't part of
     * {@link BordersFixture}'s own four-facet split -- same "standby, don't crash" body as
     * {@link #resolveFixture(Level)}, just stopping one level higher (the bundle, not a
     * specific fixture inside it).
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

        /**
     * kept private, deliberately -- {@link #isPregenReady(Level, UUID)} and
     * {@link #startPregeneration(Level, UUID)} below are the only sanctioned way any cross-module
     * reader (Boss's own tick code) reaches this fixture, per
     * wiki/frontiermode/architecture/border-pregeneration.md's "BorderAPI's new query surface"
     * section -- "Boss's tick code ... calls this rather than reaching into BordersBundle's
     * fixtures directly, the same discipline every other cross-module read in this design
     * already follows."
     */
    private static Optional<BorderPregenFixture> resolvePregenFixture(Level level) {
        return resolveBordersBundle(level).flatMap(BordersBundle::pregen);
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
     * unlike {@link #PATH}/{@link #CRUD}/{@link #RULES}/{@link #INFO}
     * above (each a facet carved out of {@link BordersFixture} itself), {@link BorderCurveFixture}
     * is a whole separate sibling fixture in the same bundle -- resolved via
     * {@link #resolveBordersBundle(Level)} rather than {@link #resolveFixture(Level)}.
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
     * the reverse lookup per
     * wiki/frontiermode/architecture/border-curve.md#query-surface -- resolves a held
     * {@link BorderCurve} record back to the border geometry (center, radius) it applies to.
     * Implemented here rather than on {@link BorderCurveFixture} itself, composing
     * {@link #border(Level, UUID)} the same way {@link #getRelevant(Player)} already
     * composes {@link #playerStatus(Player)} with a border lookup -- cross-facet
     * composition lives at this API layer, not inside one fixture reaching into a sibling.
     */
    public static Optional<Border> borderOf(Level level, BorderCurve curve) {
        return border(level, curve.borderId());
    }

    /**
     * throws {@code SatchelException.ScopeNotReady} when the level's Border facet isn't
     * resolvable yet -- same shape this method always had, just resolved via {@link #RULES}
     * instead of the raw fixture. Not-ready is only ever a routine, expected state for callers
     * reachable from a render/tick loop before something else is confirmed ready ({@link
     * BordersFixture}'s own doc) -- this method's
     * actual callers ({@code BorderSelector}'s {@code @containing}/{@code @coord} selectors) run
     * from ordinary server-side command dispatch, where the Border facet is expected to already
     * be resolvable by the time a player can even type a command. A not-ready call from there
     * isn't a routine state to quietly route around -- it would mean something else is already
     * wrong, and that should surface loudly rather than be swallowed into an empty list a caller
     * never explicitly asked to distinguish from a real "nothing here."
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
     * resolves {@code player}'s live {@link BorderPlayerStatus} snapshot -- the
     * per-player, {@code PlayerJig}-scoped derived-evaluation state ({@code BorderPlayerTick}
     * keeps this current every tick). Follows the same
     * "standby, don't crash" discipline as {@link #resolveFixture(Level)}: not ready yet (Satchel
     * not booted, scope not yet known, scope known but not ready) all fall through to
     * {@code Optional.empty()} rather than throwing, since callers like
     * {@code BorderSelector.resolveRelevant} run in ordinary command-dispatch context and a
     * player who hasn't ticked even once yet (e.g. mid-login) is a real, expected transient state,
     * not an error.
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
     * resets {@code player}'s own Frontier Sickness
     * severity climb back to 0 -- see {@link BorderPlayerStatusFixture#resetSicknessSeverity}'s
     * own doc for why this is the real fix (death/respawn otherwise leave that stateful climb
     * untouched, so it just keeps decaying from wherever it was at death, re-triggering the
     * debuff regardless of the new respawn position). Same resolution chain as
     * {@link #playerStatus(Player)}, just reaching the mutable fixture instead of its
     * read-only snapshot.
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
     * The border {@code player}'s live {@link BorderPlayerStatus} considers nearest, resolved
     * back to a real {@link Border} in their current level. Backs {@code @relevant} in
     * {@link com.arryn.frontiermode.border.server.commands.BorderSelector}. Empty whenever
     * {@link #playerStatus(Player)} is empty (not ready yet), or when it's present but
     * genuinely has no nearest border (empty dimension, or the player hasn't ticked since
     * entering one) -- {@code nearestBorderId} is null in that case per
     * {@code BorderPlayerLogic.evaluate}'s own no-borders branch.
     */
    public static Optional<Border> getRelevant(Player player) {
        return playerStatus(player)
                .map(BorderPlayerStatus::nearestBorderId)
                .flatMap(id -> border(player.level(), id));
    }

    /**
     * The Relevant Border at {@code pos} (border-vocabulary.md, Relevance): of the Borders that contain it, the one
     * Border's rules pick. Empty when no Border contains {@code pos}, or before the Border facet is ready.
     */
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

    /** The length of a growth wave, in path positions (border.md § Radius: growth in waves). */
    public static int waveLength() {
        return BorderRules.borderWaveLength();
    }

    /** A path position's step within its growth wave, 1 to {@link #waveLength()}; the last step closes the wave. */
    public static int waveStep(int pathPosition) {
        return BorderRules.waveStep(pathPosition);
    }

    /** The radius a Border at {@code pathPosition} is given (border.md § Radius: growth in waves). */
    public static int radiusForPathPosition(Level level, int pathPosition) {
        return BorderRules.radiusForPathPosition(level, pathPosition);
    }

    /**
     * raw distance past the nearest point on the Frontier's
     * boundary at an arbitrary position -- {@code min} over every {@link Border} in this level's
     * list of {@link MATH#distanceOutside(BlockPos, BlockPos, int)}, per
     * wiki/frontiermode/architecture/wilds.md#the-distance-to-frontier-query. {@code 0} means
     * {@code pos} isn't in the Wilds at all (inside or on at least one Border), matching
     * {@code distanceOutside}'s own zero-inside convention. Not resolvable yet, or no Borders
     * established, both degrade to {@code 0} rather than throwing -- same "standby, don't crash"
     * discipline as every other query on this class. {@code SickWildlife.onMobSpawnFinalize} used
     * to compute this inline per spawn (Sick Wildlife's own density hook); this is that same
     * reduction, promoted to a real accessor so Feral's own consumer isn't a second copy of it.
     */
    public static int frontierDistanceAt(Level level, BlockPos pos) {
        List<Border> borders = CRUD(level).map(BordersCrudFacet::all).orElseGet(List::of);
        return borders.stream()
                .mapToInt(b -> MATH.distanceOutside(pos, b.center(), b.radius()))
                .min()
                .orElse(0);
    }

    /**
     * Whether the Frontier line, every stretch of Border edge that no other Border covers, lies
     * within {@code reach} blocks of {@code pos} on either side (wilds.md § Near the Frontier line).
     * No Borders, or none resolvable yet, answer {@code false}.
     */
    public static boolean frontierLineWithin(Level level, BlockPos pos, int reach) {
        List<Border> borders = CRUD(level).map(BordersCrudFacet::all).orElseGet(List::of);
        return BorderMath.lineWithin(borders, pos, reach);
    }

    /**
     * {@code false} whenever the fixture itself isn't resolvable yet
     * <em>or</em> {@code borderId}'s own job hasn't completed (or was never started) -- both
     * collapse to the same boolean here, matching {@code BorderPregenFixture.isReadyFor}'s own
     * contract. Boss's position-finalization tick (see boss.md's "Three questions" section)
     * no-ops on this exactly the way it already no-ops on {@code Level.isLoaded()} being false --
     * a normal, expected wait, not an error.
     */
    public static boolean isPregenReady(Level level, UUID borderId) {
        return resolvePregenFixture(level)
                .map(fixture -> fixture.isReadyFor(borderId))
                .orElse(false);
    }

    // ---------------------------------------------------------------------
    // Mutations -- every operation that can fail returns a Result
    // ---------------------------------------------------------------------

    /**
     * Thin wrapper over {@link BordersPathFacet#grow()} -- not-ready degrades to
     * {@link Result#notReady}.
     *
     * @deprecated use the explicit-center {@link #grow(Level, BlockPos)} overload instead --
     * this no-center form defers to
     * {@link com.arryn.frontiermode.border.common.BorderRules#chooseNextCenter}/
     * {@code chooseInitialCenter} with no way for a caller to override it. Not removed:
     * {@code KeeperJigHandlers.onBordersScopeLoaded}'s level-bootstrap listener is a real,
     * legitimate remaining caller -- a fresh level's very first border genuinely has no natural
     * center to supply, which is exactly the case this overload exists for.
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
     * Overload of {@link #grow(Level)} taking an explicit center -- mirrors
     * {@link BordersPathFacet#grow(BlockPos)} one layer up, same not-ready degrade as the no-arg
     * form. {@code KeeperKind}'s defeat handler uses it to grow a border centered on the defeated
     * Keeper's home.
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
     * returns a {@link Result} -- looks the border up first so a successful removal can still
     * hand the caller the {@link Border} that was removed, same "Border on success" shape every
     * other mutating operation here follows. Before it removes anything it posts a {@link BorderChangeRequest},
     * and a refusal changes nothing and answers {@link Result#validationRejected(String)} (border.md § Change
     * requests).
     */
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
            // Shouldn't happen given the get() above just succeeded, but stay defensive rather
            // than assume -- same discipline the rest of this refactor follows.
            return Result.notFound("No such border: " + id);
        }

        // "explicit, not orphaned" -- deleting a Border explicitly deletes
        // its BorderCurve records too, per border-curve.md's "Deletion" section. A missing
        // CURVE fixture (not ready yet) is not itself a reason to fail a border deletion that
        // already succeeded above -- best-effort cleanup, logged rather than escalated.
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

    /**
     * starts {@code borderId}'s pregeneration job -- an explicit call,
     * never automatic on border creation, per border-pregeneration.md's own "Starting a border's
     * pregeneration is an explicit call" section. The direct call, paired with whatever code just
     * created the border and its matching boss record -- see that page's own framing, and
     * {@code KeeperJigHandlers.onBordersScopeLoaded}/{@code KeeperKind.onDefeat} for the call sites that
     * make it a third call alongside those two.
     *
     * <p>Idempotent: a border that already has a job (in progress or complete) still returns
     * {@link Result#success(Border)} -- "ensure this border's pregeneration has been triggered"
     * is what a caller actually wants, and it's already true either way, per
     * {@code BorderPregenFixture.start}'s own "calling this twice is safe" contract.
     *
     * <p>[Arryn] examine why the Result value is never used.
     */
    @SuppressWarnings("UnusedReturnValue")
    public static Result startPregeneration(Level level, UUID borderId) {
        Optional<Border> existing = border(level, borderId);
        if (existing.isEmpty()) {
            return Result.notFound("No such border: " + borderId);
        }

        Optional<BorderPregenFixture> fixtureOpt = resolvePregenFixture(level);
        if (fixtureOpt.isEmpty()) {
            return Result.notReady(
                    "startPregeneration called but BorderPregenFixture not available "
                            + "level=" + level.dimension().location()
            );
        }

        fixtureOpt.get().start(borderId);
        return Result.success(existing.get());
    }

    // ---------------------------------------------------------------------
    // Math -- BorderMath's own operations, routed through BorderAPI's surface so every
    // cross-module touch point into Border -- stateful or not -- goes through the one facade
    // consistently, rather than "state goes through BorderAPI, math doesn't." Namespaced under
    // MATH (BorderAPI.MATH.isInside(...), etc.) rather than flat static methods directly on
    // BorderAPI, mirroring PATH/CRUD/RULES/INFO's own grouped-facet shape above -- Math has no
    // per-level state to resolve (it's stateless geometry), so MATH is a plain nested holder, not
    // a resolver method returning Optional<Facet> the way those four are.
    //
    // BorderMath itself stays public (see its own doc) -- it's used directly by several border.*
    // sub-packages internally (fixtures, player logic, rules), and it can't be
    // made package-private to just BorderAPI's own package the way PATH/CRUD/RULES/INFO's
    // backing fixture is, since BorderAPI and BorderMath don't share a package. MATH is the
    // sanctioned path for everything outside border.common -- enforced by doc-comment discipline
    // here, not the compiler, same mitigation BordersFixture's own doc already accepts.
    // ---------------------------------------------------------------------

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

        /**
         * {@link BorderMath#distanceOutside}
         * mirrored per the facade convention -- every cross-module touch point into
         * Border, stateful or not, goes through this one surface.
         */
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
         * area-uniform sample in the annulus {@code [innerRadius, outerRadius]} around
         * {@code center} -- {@code KeeperPlacement.choosePosition}'s edge-biased boss placement
         * uses it.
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
     * Resolves {@code ref} to a live position in {@code level} (border.md, Navigator). A {@link TargetRef.RawPos}
     * answers itself; any other reference goes to the {@link TargetResolverRegistry} resolver of its type, which
     * the module that owns the type registered at init. Empty means "not resolvable now": nothing registered for
     * the type yet, or the resolver has no record for the id in this level. A normal outcome, not an error.
     */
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
