package com.arryn.frontiermode.border.common;

import net.minecraft.core.BlockPos;

import java.util.Objects;
import java.util.UUID;

/**
 * A reference to a target that {@code BorderAPI.resolveTarget} turns into a live {@link BlockPos}: a small tagged
 * union. Border never interprets what an id means; the module that owns the kind does, through the resolver it
 * registers with {@link TargetResolverRegistry}.
 *
 * <p>{@link RawPos} is a position with nothing else attached, which answers itself. There is no live-supplier variant:
 * a consumer that needs a moving position asks the module that owns it.
 */
// see wiki frontiermode/architecture/discovery-systems § Navigation lives in Border
public sealed interface TargetRef
        permits TargetRef.Boss, TargetRef.Border, TargetRef.Structure, TargetRef.RawPos {

    record Boss(UUID bossId) implements TargetRef {
        public Boss {
            Objects.requireNonNull(bossId, "bossId");
        }
    }

    record Border(UUID borderId) implements TargetRef {
        public Border {
            Objects.requireNonNull(borderId, "borderId");
        }
    }

    record Structure(UUID structureId) implements TargetRef {
        public Structure {
            Objects.requireNonNull(structureId, "structureId");
        }
    }

    record RawPos(BlockPos pos) implements TargetRef {
        public RawPos {
            Objects.requireNonNull(pos, "pos");
        }
    }
}
