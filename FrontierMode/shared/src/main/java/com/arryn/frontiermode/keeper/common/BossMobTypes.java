package com.arryn.frontiermode.keeper.common;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;

import java.util.List;
import java.util.Set;

/**
 * The one list of the mob types a Keeper can have as its body, which both sides reach:
 * {@code KeeperKind} asks {@link #isEligible}, and the eye-texture wiring walks {@link #ELIGIBLE}
 * (and fails at startup for a type with no texture). It is the union of the entity types in the
 * {@code keeper-bodies} table's default rows: the table is server-side, so its types are mirrored
 * here. Adding a Keeper body with a new entity type means adding it here and an eye texture named
 * for its registry path. The Killer Bunny is a Rabbit variant, so it adds no type.
 */
// see wiki frontiermode/architecture/boss/presentation § Client-side visual marker,
//     wiki frontiermode/architecture/keeper/stats § Keeper stats: authored through 20, formula past it
public final class BossMobTypes {

    public static final List<EntityType<? extends Mob>> ELIGIBLE = List.of(
            EntityType.RABBIT,
            EntityType.SPIDER,
            EntityType.ZOMBIE,
            EntityType.SKELETON,
            EntityType.ZOMBIFIED_PIGLIN,
            EntityType.PILLAGER,
            EntityType.VINDICATOR,
            EntityType.EVOKER
    );

    private static final Set<EntityType<?>> ELIGIBLE_SET = Set.copyOf(ELIGIBLE);

    private BossMobTypes() {
    }

    public static boolean isEligible(EntityType<?> type) {
        return ELIGIBLE_SET.contains(type);
    }
}
