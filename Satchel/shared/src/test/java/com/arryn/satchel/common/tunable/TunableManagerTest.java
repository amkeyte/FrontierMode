package com.arryn.satchel.common.tunable;

import com.arryn.satchel.common.tunable.testmods.alpha.AlphaRules;
import com.arryn.satchel.common.tunable.testmods.beta.BetaRules;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

/** {@link TunableManager} with two mods, each with a file of its own, against a temporary folder. */
class TunableManagerTest {

    private static final String HEADER = "name,type,min,max,default,value,shipped";
    private static final Function<String, Optional<Path>> NOTHING_SHIPPED = modId -> Optional.empty();

    @BeforeEach
    void registerBothMods() {
        TunableManager.resetForTest();
        TunableManager.registerMod("alpha", AlphaRules.class);
        TunableManager.registerMod("beta", BetaRules.class);
    }

    @AfterEach
    void forget() {
        TunableManager.resetForTest();
    }

    @Test
    void each_row_is_written_to_its_own_mods_file(@TempDir Path config) {
        TunableManager.load(config, NOTHING_SHIPPED);
        AlphaRules.count();
        BetaRules.speed();
        TunableManager.save();

        assertEquals(List.of(HEADER, "AlphaRules:count,INT,0,100,10,10,"), live(config, "alpha"));
        assertEquals(List.of(HEADER, "BetaRules:speed,FLOAT,0.0,10.0,1.5,1.5,"), live(config, "beta"));
    }

    @Test
    void a_missing_live_file_is_written_at_load_from_the_shipped_one(@TempDir Path dir) {
        Path shipped = file(dir.resolve("shipped.csv"), "AlphaRules:count,INT,0,100,10,42,42");
        Path config = dir.resolve("config");

        TunableManager.load(config, modId -> modId.equals("alpha") ? Optional.of(shipped) : Optional.empty());

        assertEquals(List.of(HEADER, "AlphaRules:count,INT,0,100,10,42,42"), live(config, "alpha"));
        assertEquals(List.of(HEADER), live(config, "beta"));
        assertEquals(42, AlphaRules.count());
    }

    @Test
    void a_shipped_path_with_no_file_is_an_empty_shipped_file(@TempDir Path dir) {
        TunableManager.load(dir, modId -> Optional.of(dir.resolve("no-such.csv")));

        assertEquals(10, AlphaRules.count());
    }

    @Test
    void the_merge_adopts_untouched_rows_and_keeps_hand_edited_ones(@TempDir Path dir) {
        Path shipped = file(dir.resolve("shipped.csv"),
                "AlphaRules:count,INT,0,100,10,42,42",
                "AlphaRules:extra,INT,0,100,3,8,8");
        Path config = dir.resolve("config");
        file(config.resolve("satchel-tunables/alpha.csv"),
                "AlphaRules:count,INT,0,100,10,20,20",
                "AlphaRules:extra,INT,0,100,3,5,4",
                "AlphaRules:old,INT,0,100,1,1,");

        TunableManager.load(config, modId -> modId.equals("alpha") ? Optional.of(shipped) : Optional.empty());
        TunableManager.save();

        assertEquals(List.of(HEADER,
                "AlphaRules:count,INT,0,100,10,42,42",
                "AlphaRules:extra,INT,0,100,3,5,8",
                "AlphaRules:old,INT,0,100,1,1,"), live(config, "alpha"));
    }

    @Test
    void one_key_in_two_files_is_refused(@TempDir Path config) {
        file(config.resolve("satchel-tunables/alpha.csv"), "SharedNameRules:size,INT,0,100,1,1,");
        file(config.resolve("satchel-tunables/beta.csv"), "SharedNameRules:size,INT,0,100,1,1,");

        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> TunableManager.load(config, NOTHING_SHIPPED));
        assertTrue(thrown.getMessage().contains("two mods"), thrown.getMessage());
    }

    @Test
    void one_key_constructed_by_two_mods_is_refused(@TempDir Path config) {
        TunableManager.load(config, NOTHING_SHIPPED);
        com.arryn.satchel.common.tunable.testmods.alpha.SharedNameRules.size();

        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                com.arryn.satchel.common.tunable.testmods.beta.SharedNameRules::size);
        assertTrue(thrown.getMessage().contains("two mods"), thrown.getMessage());
    }

    @Test
    void a_row_in_one_mods_file_is_refused_to_another_mods_class(@TempDir Path config) {
        file(config.resolve("satchel-tunables/beta.csv"), "SharedNameRules:size,INT,0,100,1,1,");
        TunableManager.load(config, NOTHING_SHIPPED);

        assertThrows(IllegalStateException.class,
                com.arryn.satchel.common.tunable.testmods.alpha.SharedNameRules::size);
    }

    @Test
    void a_class_no_mod_registered_answers_its_default_only_before_the_load(@TempDir Path config) {
        assertEquals(7, new Tunable("loose", 0, 10, 7).intValue());

        TunableManager.load(config, NOTHING_SHIPPED);

        assertThrows(IllegalStateException.class, () -> new Tunable("loose", 0, 10, 7));
    }

    @Test
    void a_late_registration_is_refused(@TempDir Path config) {
        TunableManager.load(config, NOTHING_SHIPPED);

        assertThrows(IllegalStateException.class,
                () -> TunableManager.registerMod("late", TunableManagerTest.class));
    }

    @Test
    void a_second_registration_and_an_overlapping_root_are_refused() {
        assertThrows(IllegalStateException.class,
                () -> TunableManager.registerMod("alpha", String.class));
        // The same package as a registered mod's.
        assertThrows(IllegalStateException.class,
                () -> TunableManager.registerMod("same", AlphaRules.class));
        // A package that holds both registered ones.
        assertThrows(IllegalStateException.class,
                () -> TunableManager.registerMod("holder", TunableManagerTest.class));

        TunableManager.resetForTest();
        TunableManager.registerMod("outer", TunableManagerTest.class);
        // A package inside a registered one.
        assertThrows(IllegalStateException.class,
                () -> TunableManager.registerMod("inner", AlphaRules.class));
    }

    @Test
    void a_reload_takes_values_from_every_file(@TempDir Path config) {
        TunableManager.load(config, NOTHING_SHIPPED);
        AlphaRules.count();
        BetaRules.speed();
        file(config.resolve("satchel-tunables/alpha.csv"), "AlphaRules:count,INT,0,100,10,11,");
        file(config.resolve("satchel-tunables/beta.csv"), "BetaRules:speed,FLOAT,0.0,10.0,1.5,2.5,");

        assertEquals(TunableOutcome.Kind.OK, TunableManager.reload(null).kind());

        assertEquals(11, AlphaRules.count());
        assertEquals(2.5f, BetaRules.speed());
    }

    @Test
    void a_reload_with_one_bad_file_changes_nothing(@TempDir Path config) {
        TunableManager.load(config, NOTHING_SHIPPED);
        AlphaRules.count();
        BetaRules.speed();
        file(config.resolve("satchel-tunables/alpha.csv"), "AlphaRules:count,INT,0,100,10,11,");
        file(config.resolve("satchel-tunables/beta.csv"), "BetaRules:speed,FLOAT,0.0,10.0,1.5,99.0,");

        assertEquals(TunableOutcome.Kind.REJECTED, TunableManager.reload(null).kind());

        assertEquals(10, AlphaRules.count());
    }

    @Test
    void a_six_column_row_is_refused(@TempDir Path config) {
        file(config.resolve("satchel-tunables/alpha.csv"), "AlphaRules:count,INT,0,100,10,10");

        assertThrows(IllegalStateException.class, () -> TunableManager.load(config, NOTHING_SHIPPED));
    }

    private static Path file(Path path, String... rows) {
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, HEADER + "\n" + String.join("\n", rows) + "\n");
            return path;
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private static List<String> live(Path config, String modId) {
        try {
            return Files.readAllLines(config.resolve("satchel-tunables").resolve(modId + ".csv"));
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
