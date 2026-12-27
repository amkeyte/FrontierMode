package com.arryn.frontiermode.core;

import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.function.Function;

/**
 * A client-side cache for a fixture reached through Satchel's scope lookup, which is too much to do for every entity on
 * every frame. It caches for one level and, while the fixture cannot be found (as it cannot in the first moments after
 * joining, before the first parcel lands), tries again at most once a second. {@code BossMarkers} and
 * {@code SentinelMarkers} each hold one. The server asks rarely and isn't cached.
 *
 * <p>A holder evicts it on {@code ScopeEvent.Unloaded} through {@link #evict}, so it never keeps the last world's level
 * and fixture alive. It names no client class, so it loads on a dedicated server.
 */
public final class ClientFixtureCache<T> {

    private static final long RETRY_TICKS = 20;

    private final Function<Level, Optional<T>> resolver;
    private Level cachedLevel;
    private T cached;
    private long nextResolveTick;

    public ClientFixtureCache(Function<Level, Optional<T>> resolver) {
        this.resolver = resolver;
    }

    public Optional<T> get(Level level) {
        if (level != cachedLevel) {
            cachedLevel = level;
            cached = null;
            nextResolveTick = 0;
        }
        if (cached == null) {
            long now = level.getGameTime();
            if (now < nextResolveTick) {
                return Optional.empty();
            }
            cached = resolver.apply(level).orElse(null);
            if (cached == null) {
                nextResolveTick = now + RETRY_TICKS;
                return Optional.empty();
            }
        }
        return Optional.of(cached);
    }

    /**
     * Drops the cache if it holds {@code level}: called when that level's scope unloads. Any other level is a no-op,
     * so the caller needs no side or jig check.
     */
    public void evict(Level level) {
        if (level == cachedLevel) {
            cachedLevel = null;
            cached = null;
            nextResolveTick = 0;
        }
    }
}
