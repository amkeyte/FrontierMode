package com.arryn.frontiermode.keeper;

import com.arryn.frontiermode.keeper.blocks.GalenaBlock;
import com.arryn.frontiermode.keeper.blocks.GalenaPostBlock;
import com.arryn.frontiermode.keeper.blocks.GalenaStairsBlock;
import com.arryn.frontiermode.structure.blocks.CairnCapBlock;
import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Objects;

/**
 * How Keepers plan a path through Galena, whose form differs by line (keeper/pad.md § Passing through). A block tells
 * path finding its type without saying which mob is asking, so a passable Galena block calls itself a type every mob is
 * blocked by, and a Keeper is told what that type costs it. Each line's mod entry installs its source once, before the
 * blocks are built.
 */
@PlatformBound(reason = "vanilla calls that differ by line")
public final class KeeperLine {

    /** How a line builds the blocks and prices their type. Implemented once per line. */
    public interface Source {

        GalenaBlock galena(BlockBehaviour.Properties properties);

        GalenaPostBlock post(BlockBehaviour.Properties properties);

        GalenaStairsBlock stairs(BlockState base, BlockBehaviour.Properties properties);

        CairnCapBlock cairnCap(BlockBehaviour.Properties properties);

        void planThroughGalena(Mob mob, float cost);
    }

    private static volatile Source source;

    private KeeperLine() {
    }

    /** Installs the line's source. Once: a second call throws. */
    public static synchronized void install(Source installed) {
        Objects.requireNonNull(installed, "installed");
        if (source != null) {
            throw new IllegalStateException("The Keeper line is already installed");
        }
        source = installed;
    }

    /** {@code galena}, which a Keeper passes through. */
    public static GalenaBlock galena(BlockBehaviour.Properties properties) {
        return required().galena(properties);
    }

    public static GalenaPostBlock post(BlockBehaviour.Properties properties) {
        return required().post(properties);
    }

    public static GalenaStairsBlock stairs(BlockState base, BlockBehaviour.Properties properties) {
        return required().stairs(base, properties);
    }

    public static CairnCapBlock cairnCap(BlockBehaviour.Properties properties) {
        return required().cairnCap(properties);
    }

    /** Lets {@code mob} plan paths through those blocks, each costing it {@code cost}. */
    public static void planThroughGalena(Mob mob, float cost) {
        required().planThroughGalena(mob, cost);
    }

    private static Source required() {
        Source installed = source;
        if (installed == null) {
            throw new IllegalStateException("No Keeper line is installed: the mod entry installs one first");
        }
        return installed;
    }
}
