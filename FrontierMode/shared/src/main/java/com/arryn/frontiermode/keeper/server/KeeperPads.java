package com.arryn.frontiermode.keeper.server;

import com.arryn.frontiermode.core.FrontierIds;
import com.arryn.frontiermode.keeper.KeeperAPI;
import com.arryn.frontiermode.keeper.KeeperBodies;
import com.arryn.frontiermode.keeper.PadPlanner;
import com.arryn.frontiermode.keeper.common.PadKits;
import com.arryn.frontiermode.keeper.common.PadSizes;
import com.arryn.frontiermode.keeper.common.fixture.KeeperRecord;
import com.arryn.satchel.common.platform.PlatformBound;
import com.arryn.satchel.common.util.Ids;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Reads the pad file and the kit files, and picks from them for a Keeper: its tier, its core and one of the tier's
 * banks. Nothing is cached, so the next Keeper has what a {@code /reload} brought.
 */
// see wiki frontiermode/architecture/keeper/pad § The pad file
@PlatformBound(reason = "structure templates")
public final class KeeperPads {

    private static final int LEVEL_20 = 20;

    private static final ResourceLocation FILE = FrontierIds.of("keeper_pads.json");

    private KeeperPads() {
    }

    /** The pad file as it is now, checked whole against the kit files. Server only. */
    public static PadKits read(Level level) {
        ServerLevel server = (ServerLevel) level;
        try (Reader file = server.getServer().getResourceManager().openAsReader(FILE)) {
            return PadKits.read(file, name -> template(server, name)
                    .map(StructureTemplate::getSize)
                    .map(size -> new PadKits.Size(size.getX(), size.getZ())));
        } catch (IOException e) {
            throw new UncheckedIOException("The pad file " + FILE + " could not be read", e);
        }
    }

    /** What {@code keeper}'s search goes by, from the pad file as it is now. Server only. */
    public static PadSizes sizes(Level level, KeeperRecord keeper) {
        PadKits pads = read(level);
        int core = core(pads, keeper);
        return new PadSizes(core, PadPlanner.widest(core, tier(pads, keeper).kits()));
    }

    /** The side of the core {@code keeper}'s own pad has: an old pad fits it if its core is no smaller. */
    public static int core(PadKits pads, KeeperRecord keeper) {
        return PadPlanner.coreSide(KeeperBodies.footprint(keeper), tier(pads, keeper).roll().coreMin());
    }

    /** The plan for {@code keeper}'s pad, rolled from its tier and one of that tier's banks. */
    static PadPlanner.Plan plan(PadKits pads, KeeperRecord keeper, RandomSource random) {
        PadKits.Tier tier = tier(pads, keeper);
        List<PadKits.Bank> banks = tier.banks();
        PadKits.Bank bank = banks.get(random.nextInt(banks.size()));
        return PadPlanner.plan(core(pads, keeper), tier.roll(), bank.kits(), random);
    }

    // Position 20 takes level20, any other milestone takes milestone, every other Keeper the tier with the highest
    // fromPosition at or below its path position.
    private static PadKits.Tier tier(PadKits pads, KeeperRecord keeper) {
        if (keeper.pathPosition().orElse(0) == LEVEL_20) {
            return named(pads, PadKits.LEVEL_20);
        }
        if (KeeperAPI.isMilestone(keeper)) {
            return named(pads, PadKits.MILESTONE);
        }
        // A hand-placed Keeper can stand at layer 0; it takes the first tier. The file has one from path position 1.
        int position = Math.max(KeeperAPI.pathPositionOf(keeper), 1);
        return pads.tiers().stream()
                .filter(tier -> tier.fromPosition().isPresent() && tier.fromPosition().getAsInt() <= position)
                .max(Comparator.comparingInt(tier -> tier.fromPosition().getAsInt()))
                .orElseThrow();
    }

    // The file has both of the named tiers.
    private static PadKits.Tier named(PadKits pads, String name) {
        return pads.tiers().stream().filter(tier -> tier.name().equals(name)).findFirst().orElseThrow();
    }

    /** The structure behind a kit the pad file names. Reading that file has found every one of them. */
    static StructureTemplate kit(ServerLevel level, String name) {
        return template(level, name)
                .orElseThrow(() -> new IllegalStateException("No pad kit file " + FrontierIds.MOD_ID + ":pad/" + name));
    }

    // A name that makes no valid id has no file either.
    private static Optional<StructureTemplate> template(ServerLevel level, String name) {
        return Ids.parse(FrontierIds.MOD_ID + ":pad/" + name).flatMap(level.getStructureManager()::get);
    }
}
