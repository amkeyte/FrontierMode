package com.arryn.frontiermode.border.common;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The {@link TargetResolver} of each {@link TargetType}. The module that owns a type registers its resolver at init,
 * and {@code BorderAPI.resolveTarget} looks it up by tag without importing that module's types. The Keeper module
 * registers {@link TargetType#BOSS}; the other two types have no resolver, so a reference to one resolves to nothing. A
 * static map filled once at init.
 */
// see wiki frontiermode/architecture/discovery-systems § Navigation lives in Border
public final class TargetResolverRegistry {

    private TargetResolverRegistry() {}

    private static final Map<TargetType, TargetResolver> RESOLVERS = new ConcurrentHashMap<>();

    public static void register(TargetType type, TargetResolver resolver) {
        RESOLVERS.put(
                Objects.requireNonNull(type, "type"),
                Objects.requireNonNull(resolver, "resolver")
        );
    }

    public static void unregister(TargetType type) {
        RESOLVERS.remove(Objects.requireNonNull(type, "type"));
    }

    public static Optional<TargetResolver> get(TargetType type) {
        Objects.requireNonNull(type, "type");
        return Optional.ofNullable(RESOLVERS.get(type));
    }
}
