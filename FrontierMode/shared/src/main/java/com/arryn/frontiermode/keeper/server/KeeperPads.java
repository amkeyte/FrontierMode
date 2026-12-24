package com.arryn.frontiermode.keeper.server;

import com.arryn.frontiermode.core.FrontierIds;
import com.arryn.frontiermode.keeper.KeeperAPI;
import com.arryn.frontiermode.keeper.KeeperBodies;
import com.arryn.frontiermode.keeper.PadPlanner;
import com.arryn.frontiermode.keeper.common.fixture.KeeperRecord;
import com.arryn.satchel.common.platform.PlatformBound;
import com.arryn.satchel.common.tunable.CellType;
import com.arryn.satchel.common.tunable.TuningTable;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * The pad's tuning and its kit files (keeper/pad.md § Kits, banks and tiers): which tier a Keeper takes, which bank
 * it draws, and the structure file behind each kit name. A tier with no bank, or a name with no file, is a programming
 * error and throws.
 */
@PlatformBound(reason = "structure templates")
public final class KeeperPads {

    private static final int LEVEL_20 = 20;

    private static final TuningTable BANKS = TuningTable.builder(FrontierIds.of("keeper-pad-banks"))
            .freeKeys("name", CellType.STRING)
            .column("tier", CellType.STRING)
            .column("kits", CellType.STRING)
            .build();

    private static final TuningTable TIERS = TuningTable.builder(FrontierIds.of("keeper-pad-tiers"))
            .freeKeys("tier", CellType.STRING)
            .optionalColumn("fromPosition", CellType.INT)
            .column("posts0", CellType.INT)
            .column("posts1", CellType.INT)
            .column("posts2", CellType.INT)
            .column("posts3", CellType.INT)
            .column("posts4", CellType.INT)
            .column("coreMin", CellType.INT)
            .build();

    private KeeperPads() {
    }

    /** The side of the core {@code keeper}'s own pad has: an old pad fits it if its core is no smaller. */
    public static int core(KeeperRecord keeper) {
        return PadPlanner.coreSide(KeeperBodies.footprint(keeper), tier(keeper).getInt("coreMin"));
    }

    /** The side of the widest pad {@code keeper} could roll, from any of its tier's banks. Server only. */
    public static int widest(Level level, KeeperRecord keeper) {
        ServerLevel server = (ServerLevel) level;
        List<PadPlanner.Kit> kits = banks(tier(keeper)).stream().flatMap(bank -> kits(server, bank).stream()).toList();
        return PadPlanner.widest(core(keeper), kits);
    }

    /** The plan for {@code keeper}'s pad, rolled from its tier and one of that tier's banks. */
    static PadPlanner.Plan plan(ServerLevel level, KeeperRecord keeper, RandomSource random) {
        TuningTable.Row tier = tier(keeper);
        List<TuningTable.Row> banks = banks(tier);
        TuningTable.Row bank = banks.get(random.nextInt(banks.size()));

        PadPlanner.Tier rolled = new PadPlanner.Tier(List.of(tier.getInt("posts0"), tier.getInt("posts1"),
                tier.getInt("posts2"), tier.getInt("posts3"), tier.getInt("posts4")), tier.getInt("coreMin"));
        return PadPlanner.plan(core(keeper), rolled, kits(level, bank), random);
    }

    private static List<TuningTable.Row> banks(TuningTable.Row tier) {
        List<TuningTable.Row> banks = BANKS.rows().stream()
                .filter(bank -> bank.getString("tier").equals(tier.key()))
                .toList();
        if (banks.isEmpty()) {
            throw new IllegalStateException("keeper-pad-banks has no bank for tier '" + tier.key() + "'");
        }
        return banks;
    }

    private static List<PadPlanner.Kit> kits(ServerLevel level, TuningTable.Row bank) {
        return Arrays.stream(bank.getString("kits").split(";"))
                .map(String::trim)
                .map(name -> kit(level, name))
                .toList();
    }

    // Position 20 takes level20, any other milestone takes milestone, every other Keeper the row with the highest
    // fromPosition at or below its path position.
    private static TuningTable.Row tier(KeeperRecord keeper) {
        if (keeper.pathPosition().orElse(0) == LEVEL_20) {
            return TIERS.row("level20");
        }
        if (KeeperAPI.isMilestone(keeper)) {
            return TIERS.row("milestone");
        }
        // A hand-placed Keeper can stand at layer 0; it takes the first tier.
        int position = Math.max(KeeperAPI.pathPositionOf(keeper), 1);
        return TIERS.rows().stream()
                .filter(row -> row.has("fromPosition") && row.getInt("fromPosition") <= position)
                .max(Comparator.comparingInt(row -> row.getInt("fromPosition")))
                .orElseThrow(() -> new IllegalStateException(
                        "keeper-pad-tiers has no tier for path position " + position));
    }

    static StructureTemplate template(ServerLevel level, String name) {
        return level.getStructureManager().get(FrontierIds.of("pad/" + name))
                .orElseThrow(() -> new IllegalStateException("No pad kit file frontiermode:pad/" + name));
    }

    private static PadPlanner.Kit kit(ServerLevel level, String name) {
        Vec3i size = template(level, name).getSize();
        return new PadPlanner.Kit(name, size.getX(), size.getZ());
    }
}
