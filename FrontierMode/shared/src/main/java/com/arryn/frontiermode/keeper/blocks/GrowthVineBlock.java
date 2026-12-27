package com.arryn.frontiermode.keeper.blocks;

import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import org.jetbrains.annotations.NotNull;

/**
 * The vine of a milestone Keeper's amethyst growth: one block of a strand down a trunk, or a patch on its own. It has a
 * part besides what every piece has, which says how it is drawn.
 */
// see wiki frontiermode/architecture/keeper/growth § A vine's part
@PlatformBound(reason = "registration")
@SuppressWarnings("deprecation")
public class GrowthVineBlock extends GrowthBlock {

    /** Which piece of a vine a block is. */
    public enum Part implements StringRepresentable {
        /** The lowest block of a strand, or its only one. */
        END("end"),
        /** A block of a strand with another under it. */
        MIDDLE("middle"),
        /** A block on its own, chosen when it is placed. It stays one, whatever is above or below it. */
        PATCH("patch");

        private final String name;

        Part(String name) {
            this.name = name;
        }

        @Override
        public @NotNull String getSerializedName() {
            return name;
        }
    }

    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

    public GrowthVineBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(PART, Part.END));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PART);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
                                  BlockPos pos, BlockPos neighborPos) {
        // It may be gone, with what it held to.
        BlockState updated = super.updateShape(state, direction, neighbor, level, pos, neighborPos);
        return direction == Direction.DOWN && updated.is(this) ? over(updated, neighbor) : updated;
    }

    /**
     * {@code vine} as it is drawn over {@code below}: the middle of a strand over a vine that points the same way and is no
     * patch, and the end of one over anything else. A patch is left as it is.
     */
    public static BlockState over(BlockState vine, BlockState below) {
        if (vine.getValue(PART) == Part.PATCH) {
            return vine;
        }
        boolean goesOn = below.is(vine.getBlock()) && below.getValue(PART) != Part.PATCH
                && below.getValue(FACING) == vine.getValue(FACING);
        return vine.setValue(PART, goesOn ? Part.MIDDLE : Part.END);
    }
}
