package test.arryn.frontiermode.keeper.common;

import com.arryn.frontiermode.keeper.PadPlanner;
import com.arryn.frontiermode.keeper.common.PadKits;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.zip.GZIPInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Reading and checking the pad file: a made-up one with each mistake the page lists, and the one that ships, with the
 * kit files of the line this runs on.
 */
// see wiki frontiermode/architecture/keeper/pad § The pad file
public class PadKitsTest {

    private static final Map<String, PadKits.Size> SIZES = Map.of(
            "stump", new PadKits.Size(1, 1), "huge_post", new PadKits.Size(4, 4), "quarter", new PadKits.Size(7, 7));

    private static final String GOOD = """
            {
              "early": { "fromPosition": 1, "posts": [30, 60, 10, 0, 0], "coreMin": 3,
                         "banks": { "ruined": { "stump": 1, "huge_post": 3 }, "bare": { "stump": 2 } } },
              "milestone": { "posts": [0, 0, 0, 0, 100], "coreMin": 3, "banks": { "whole": { "stump": 1 } } },
              "level20": { "posts": [0, 0, 0, 0, 100], "coreMin": 5, "banks": { "ring": { "quarter": 4 } } }
            }
            """;

    private static PadKits read(String json) {
        return PadKits.read(new StringReader(json), name -> Optional.ofNullable(SIZES.get(name)));
    }

    @Test
    public void aGoodFileReads() {
        PadKits pads = read(GOOD);

        assertEquals(List.of("early", "milestone", "level20"), pads.tiers().stream().map(PadKits.Tier::name).toList());
        PadKits.Tier early = pads.tiers().get(0);
        assertEquals(OptionalInt.of(1), early.fromPosition());
        assertEquals(new PadPlanner.Tier(List.of(30, 60, 10, 0, 0), 3), early.roll());
        assertEquals(List.of("ruined", "bare"), early.banks().stream().map(PadKits.Bank::name).toList());
        assertEquals(List.of(new PadPlanner.Kit("stump", 1, 1, 1), new PadPlanner.Kit("huge_post", 4, 4, 3),
                new PadPlanner.Kit("stump", 1, 1, 2)), early.kits());
        assertEquals(OptionalInt.empty(), pads.tiers().get(1).fromPosition());
    }

    @Test
    public void aFieldThatIsMissingUnknownOrOfTheWrongKindThrows() {
        assertFault("\"coreMin\": 3,\n", "\n", "early", "coreMin");
        assertFault("\"fromPosition\": 1, ", "", "early", "fromPosition");
        assertFault("\"fromPosition\": 1,", "\"fromPosition\": 1, \"weight\": 1,", "early", "weight");
        assertFault("\"milestone\": { ", "\"milestone\": { \"fromPosition\": 5, ", "milestone", "fromPosition");
        assertFault("\"fromPosition\": 1", "\"fromPosition\": \"1\"", "early", "fromPosition");
        assertFault("[30, 60, 10, 0, 0]", "[30, 60, 10, 0]", "early", "posts");
        assertFault("[30, 60, 10, 0, 0]", "30", "early", "posts");
        assertFault("\"coreMin\": 5", "\"coreMin\": 4", "level20", "coreMin");
        assertFault("\"coreMin\": 5", "\"coreMin\": 15", "level20", "coreMin");
        assertFault("{ \"quarter\": 4 }", "[]", "level20", "ring");
        assertFault("\"quarter\": 4", "\"quarter\": 4.5", "level20", "ring", "quarter");
        assertThrows(IllegalStateException.class, () -> read("{ \"early\": "));
        assertThrows(IllegalStateException.class, () -> read(""));
    }

    @Test
    public void aWeightBelowZeroOrNoWeightAtAllThrows() {
        assertFault("[30, 60, 10, 0, 0]", "[30, -1, 10, 0, 0]", "early", "posts");
        assertFault("[30, 60, 10, 0, 0]", "[0, 0, 0, 0, 0]", "early", "posts");
    }

    @Test
    public void aTierThatHasToBeThereAndIsNotThrows() {
        assertFault("\"milestone\"", "\"later\"", "later", "fromPosition");
        assertFault("\"milestone\": { ", "\"later\": { \"fromPosition\": 8, ", "milestone");
        assertFault("\"level20\": { ", "\"later\": { \"fromPosition\": 8, ", "level20");
        assertFault("\"fromPosition\": 1", "\"fromPosition\": 2", "path position 1");
    }

    @Test
    public void aTierWithNoBankAndABankWithNoKitThrow() {
        assertFault("{ \"ring\": { \"quarter\": 4 } }", "{}", "level20");
        assertFault("{ \"quarter\": 4 }", "{}", "level20", "ring");
    }

    @Test
    public void aKitWithNoFileOrAPushBelowZeroThrows() {
        assertFault("\"huge_post\"", "\"hug_post\"", "early", "ruined", "hug_post");
        assertFault("\"huge_post\": 3", "\"huge_post\": -1", "early", "ruined", "huge_post");
    }

    @Test
    public void aKitPastTheMiddleRowOrTheCapThrows() {
        assertFault("\"huge_post\": 3", "\"huge_post\": 1", "early", "ruined", "huge_post", "middle row");
        assertFault("\"quarter\": 4", "\"quarter\": 3", "level20", "ring", "quarter", "middle row");
        assertFault("\"quarter\": 4", "\"quarter\": 5", "level20", "ring", "quarter", "wider than 13");
    }

    // The good file with one thing changed fails, and the message names every part given.
    private static void assertFault(String part, String wrong, String... named) {
        assertTrue(GOOD.contains(part), "nothing to change: " + part);
        String json = GOOD.replaceFirst(java.util.regex.Pattern.quote(part),
                java.util.regex.Matcher.quoteReplacement(wrong));
        String message = assertThrows(IllegalStateException.class, () -> read(json), wrong).getMessage();
        for (String name : named) {
            assertTrue(message.contains(name), "'" + name + "' is not named in: " + message);
        }
    }

    // ------------------------------------------------------------------
    // The file that ships
    // ------------------------------------------------------------------

    private static final Set<String> A_KEEPER_PASSES =
            Set.of("frontiermode:galena", "frontiermode:galena_post", "frontiermode:galena_stairs");

    /** One block a kit places, at its place in the kit. */
    private record Cell(int x, int y, int z, String block) {
    }

    @Test
    public void theFileThatShipsIsRightForTheKitFilesThatShip() throws IOException {
        PadKits pads;
        try (InputStream file = resource("keeper_pads.json").orElseThrow();
             Reader json = new InputStreamReader(file, StandardCharsets.UTF_8)) {
            pads = PadKits.read(json, name -> kitFile(name).map(kit -> {
                ListTag size = kit.getList("size", Tag.TAG_INT);
                return new PadKits.Size(size.getInt(0), size.getInt(2));
            }));
        }
        for (PadKits.Tier tier : pads.tiers()) {
            for (PadPlanner.Kit kit : tier.kits()) {
                List<Cell> cells = cells(kitFile(kit.name()).orElseThrow());
                assertFalse(cells.isEmpty(), kit.name() + " holds no block");
                assertEquals(List.of(), inAKeepersWay(kit, tier.roll().coreMin(), cells),
                        "tier '" + tier.name() + "', kit '" + kit.name() + "'");
            }
        }
    }

    @Test
    public void whatStandsInAKeepersWayIsFound() {
        PadPlanner.Kit quarter = new PadPlanner.Kit("quarter", 7, 7, 4);
        Cell lanternOutside = new Cell(3, 2, 6, "frontiermode:frontier_lantern");
        Cell lanternOverTheCore = new Cell(4, 2, 4, "frontiermode:frontier_lantern");
        Cell floorOverTheCore = new Cell(5, 1, 4, "frontiermode:pad_floor");
        Cell postOverTheCore = new Cell(6, 0, 5, "frontiermode:galena_post");
        Cell postOnTheCenter = new Cell(6, 0, 6, "frontiermode:galena_post");
        Cell postOverhead = new Cell(6, 3, 6, "frontiermode:galena_post");

        assertEquals(List.of(lanternOverTheCore, floorOverTheCore, postOnTheCenter), inAKeepersWay(quarter, 5,
                List.of(lanternOutside, lanternOverTheCore, floorOverTheCore, postOverTheCore, postOnTheCenter,
                        postOverhead)));
    }

    // What a kit holds over the core that it may not (keeper/pad.md § Kits, banks and tiers): anything but the three
    // blocks a Keeper passes through, and anything at all right above the center.
    private static List<Cell> inAKeepersWay(PadPlanner.Kit kit, int core, List<Cell> cells) {
        int center = kit.push() + core / 2;
        return cells.stream()
                .filter(cell -> cell.x() >= kit.push() && cell.z() >= kit.push())
                .filter(cell -> !A_KEEPER_PASSES.contains(cell.block())
                        || cell.x() == center && cell.y() == 0 && cell.z() == center)
                .toList();
    }

    // The blocks a kit places: its empty cells are skipped.
    private static List<Cell> cells(CompoundTag kit) {
        ListTag palette = kit.getList("palette", Tag.TAG_COMPOUND);
        List<Cell> cells = new ArrayList<>();
        for (Tag tag : kit.getList("blocks", Tag.TAG_COMPOUND)) {
            CompoundTag block = (CompoundTag) tag;
            String name = palette.getCompound(block.getInt("state")).getString("Name");
            if (!name.equals("minecraft:air") && !name.equals("minecraft:structure_block")) {
                ListTag pos = block.getList("pos", Tag.TAG_INT);
                cells.add(new Cell(pos.getInt(0), pos.getInt(1), pos.getInt(2), name));
            }
        }
        return cells;
    }

    // The folder's name differs by line, and each line's classpath holds its own.
    private static Optional<CompoundTag> kitFile(String name) {
        try (InputStream file = resource("structures/pad/" + name + ".nbt")
                .or(() -> resource("structure/pad/" + name + ".nbt")).orElse(null)) {
            if (file == null) {
                return Optional.empty();
            }
            CompoundTag kit = NbtIo.read(new DataInputStream(new GZIPInputStream(file)));
            assertNotNull(kit, name);
            return Optional.of(kit);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Optional<InputStream> resource(String path) {
        return Optional.ofNullable(PadKitsTest.class.getResourceAsStream("/data/frontiermode/" + path));
    }
}
