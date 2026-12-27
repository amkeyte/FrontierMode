package com.arryn.frontiermode.sentinel;

import com.arryn.frontiermode.FrontierKeys;
import com.arryn.frontiermode.core.ClientFixtureCache;
import com.arryn.frontiermode.sentinel.common.fixture.SentinelFixture;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.level.LevelJig;
import com.arryn.satchel.common.jig.level.LevelScope;
import com.arryn.satchel.common.lifecycle.ScopeEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;

import java.util.Optional;

/**
 * Whether an entity is a Sentinel, and how big it is, on either side: the one place that the scale handlers ask. On the
 * server it reads the record on the mob ({@link SentinelData}), so a Sentinel enters the world at its own size once its
 * writer has refreshed its dimensions. On the client it reads the synced {@link SentinelFixture}. It names no client
 * class, so it loads on a dedicated server.
 *
 * <p>It is reached from the {@code Entity} constructor, by the size event, so it takes a null level, and from every
 * rendered frame, so whatever can't be a Sentinel is turned away before any fixture lookup.
 */
// see wiki frontiermode/architecture/sentinels/records § SentinelFixture: the synced record
public final class SentinelMarkers {

    private static final ClientFixtureCache<SentinelFixture> CLIENT_FIXTURE =
            new ClientFixtureCache<>(SentinelMarkers::fixture);

    private SentinelMarkers() {
    }

    /**
     * True if {@code entity} could be a sentinel: a {@code MONSTER}-category mob on a real level.
     * Conversion admits only {@code MONSTER}-category mobs, so nothing else can be one.
     */
    public static boolean isCandidate(Entity entity) {
        return entity instanceof Mob
                && entity.getType().getCategory() == MobCategory.MONSTER
                && entity.level() != null;
    }

    /** True if {@code entity} is a known sentinel. */
    public static boolean isSentinel(Entity entity) {
        if (!isCandidate(entity) || !Satchel.isReady()) {
            return false;
        }
        Level level = entity.level();
        return Satchel.isClient()
                ? CLIENT_FIXTURE.get(level).map(f -> f.isSentinel(entity.getUUID())).orElse(false)
                : SentinelData.has(entity);
    }

    /** The sentinel's size multiplier, or {@code 1.0} for anything that isn't a known sentinel. */
    public static float scaleOf(Entity entity) {
        if (!isCandidate(entity) || !Satchel.isReady()) {
            return 1.0F;
        }
        Level level = entity.level();
        // The side check is Satchel's, and only once Satchel is ready: isClient() throws on a thread no side is
        // bound to, which an Entity constructor can run on before the foundation is up.
        return Satchel.isClient()
                ? CLIENT_FIXTURE.get(level).map(f -> f.scaleOf(entity.getUUID())).orElse(1.0F)
                : SentinelData.scaleOf(entity);
    }

    /**
     * Drops the client's cached fixture when its level unloads. {@code SentinelJigConfig} subscribes it to
     * {@code ScopeEvent.Unloaded}, which the side's bus fires for every scope. It needs no jig check: the cache
     * compares levels itself, so any scope but the cached level's changes nothing.
     */
    static void onScopeUnloaded(ScopeEvent.Unloaded event) {
        if (event.info().scope() instanceof LevelScope scope) {
            CLIENT_FIXTURE.evict(scope.level());
        }
    }

    /** The client's synced sentinel fixture, cached; for the client Trinket's tick. Empty until it arrives. */
    static Optional<SentinelFixture> clientFixture(Level level) {
        return CLIENT_FIXTURE.get(level);
    }

    /**
     * The level's {@link SentinelFixture} on either side, or empty while Satchel or the level's scope isn't ready. It
     * never logs: not being ready is normal for the first moments in a world, and render and tick code call this.
     */
    public static Optional<SentinelFixture> fixture(Level level) {
        if (!Satchel.isReady()) {
            return Optional.empty();
        }
        LevelScope scope = new LevelScope(level);
        if (Satchel.tryReadyScopeInfo(FrontierKeys.SENTINEL_JIG, scope).isEmpty()) {
            return Optional.empty();
        }
        var jig = (LevelJig) Satchel.require().requireJigInfo(FrontierKeys.SENTINEL_JIG).jig;
        return jig.getOrCreate(scope, FrontierKeys.SENTINEL_BUNDLE).get(FrontierKeys.SENTINEL);
    }
}
