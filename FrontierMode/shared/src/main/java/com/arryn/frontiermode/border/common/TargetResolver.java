package com.arryn.frontiermode.border.common;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.UUID;

/**
 * Resolves one {@link TargetType}'s {@code id} to a live position in {@code level}. The module that owns the type
 * registers one with {@link TargetResolverRegistry}. The level is needed because every target of this kind is held in a
 * level-scoped fixture, so an id means nothing without it.
 *
 * <p>Empty means "not resolvable now", such as no record of the id in this level: a normal outcome, not an error.
 */
// see wiki frontiermode/architecture/discovery-systems § Navigation lives in Border
@FunctionalInterface
public interface TargetResolver {
    Optional<BlockPos> resolve(Level level, UUID id);
}
