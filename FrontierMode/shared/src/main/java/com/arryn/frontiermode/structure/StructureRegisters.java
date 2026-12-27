package com.arryn.frontiermode.structure;

import com.arryn.frontiermode.core.FrontierLine;
import com.arryn.frontiermode.core.FrontierRegistrar;
import com.arryn.frontiermode.structure.blocks.CairnCapBlock;
import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.function.Supplier;

/** What the structure module registers: the Cairn cap, through {@link FrontierRegistrar}. */
// see wiki frontiermode/architecture/cairn § The cap
@PlatformBound(reason = "registration")
public final class StructureRegisters {

    private StructureRegisters() {
    }

    /** Loads this class, which registers on load. {@code FrontierBoot} calls it once the registrar is installed. */
    public static void load() {
    }

    /**
     * The top block of a Cairn, with the properties of vanilla's Chiseled Stone Bricks. It drops nothing, and it
     * doesn't suffocate a Keeper passing through it.
     */
    public static final Supplier<Block> CAIRN_CAP =
            FrontierRegistrar.block("cairn_cap", () -> new CairnCapBlock(
                    FrontierLine.copyProperties(Blocks.CHISELED_STONE_BRICKS).noLootTable()
                    .isSuffocating((state, level, pos) -> false)));
}
