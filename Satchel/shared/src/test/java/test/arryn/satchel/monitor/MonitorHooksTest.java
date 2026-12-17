package test.arryn.satchel.monitor;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Monitor page, Keeping track of the exceptions: a class outside the monitor's package that imports anything from it
 * but {@code Measure} carries {@code @MonitorHook}, and the marked classes are the ones in {@code monitor-hooks.txt}.
 */
class MonitorHooksTest {

    /** The left column of the Monitor page's table of exceptions, which a listed class names the row of. */
    private static final Set<String> ROWS = Set.of(
            "Mixins are for a behavior a line has no event for",
            "A class does its own job and nothing else",
            "A call into Satchel reads the thread's side binding",
            "Outside the monitor's package, only Measure is imported");

    private static final String MONITOR_PACKAGE = "com.arryn.satchel.common.monitor";
    private static final Pattern PACKAGE = Pattern.compile("^package\\s+([\\w.]+);", Pattern.MULTILINE);
    private static final Pattern IMPORT = Pattern.compile(
            "^import\\s+" + Pattern.quote(MONITOR_PACKAGE) + "\\.(\\w+|\\*);", Pattern.MULTILINE);
    private static final Pattern MARKER = Pattern.compile("@MonitorHook\\(why\\s*=\\s*\"[^\"]+\"\\)");

    private record Entry(String name, String row, String why) {}

    @Test
    void a_class_that_imports_the_monitor_is_marked_and_listed() throws IOException {
        Set<String> importers = new TreeSet<>();
        Set<String> marked = new TreeSet<>();
        for (Path root : roots()) {
            try (Stream<Path> files = Files.walk(root)) {
                for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                    String text = Files.readString(file, StandardCharsets.UTF_8);
                    Matcher pkg = PACKAGE.matcher(text);
                    if (!pkg.find() || pkg.group(1).equals(MONITOR_PACKAGE)) continue;
                    String name = pkg.group(1) + "." + file.getFileName().toString().replace(".java", "");

                    boolean importsMore = false;
                    Matcher imports = IMPORT.matcher(text);
                    while (imports.find()) if (!imports.group(1).equals("Measure")) importsMore = true;
                    if (importsMore) importers.add(name);
                    if (MARKER.matcher(text).find()) marked.add(name);
                }
            }
        }

        assertTrue(!importers.isEmpty(), "the scan found no class that imports the monitor, so it checked nothing");
        Set<String> unmarked = new TreeSet<>(importers);
        unmarked.removeAll(marked);
        assertTrue(unmarked.isEmpty(), "These classes import the monitor and need @MonitorHook(why = \"...\") and a "
                + "line in monitor-hooks.txt (Monitor, Keeping track of the exceptions): " + unmarked);

        Set<String> listed = new TreeSet<>();
        for (Entry entry : list()) listed.add(entry.name());
        Set<String> notListed = new TreeSet<>(marked);
        notListed.removeAll(listed);
        assertTrue(notListed.isEmpty(), "These classes carry @MonitorHook and are not in monitor-hooks.txt: " + notListed);
        Set<String> notMarked = new TreeSet<>(listed);
        notMarked.removeAll(marked);
        assertTrue(notMarked.isEmpty(),
                "These classes are in monitor-hooks.txt and carry no @MonitorHook, or do not exist: " + notMarked);
    }

    @Test
    void every_listed_class_names_a_row_of_the_table_and_says_why() {
        Set<String> names = new HashSet<>();
        for (Entry entry : list()) {
            assertTrue(names.add(entry.name()), "listed twice: " + entry.name());
            for (String row : entry.row().split("\\s;\\s")) {
                assertTrue(ROWS.contains(row.trim()), entry.name() + " names a row that is not in the table: " + row);
            }
            assertTrue(!entry.why().isBlank(), entry.name() + " gives no reason");
        }
        assertTrue(!names.isEmpty(), "monitor-hooks.txt lists nothing");
    }

    @Test
    void the_list_reads_one_class_to_a_line() {
        assertEquals(List.of("a.B", "c.D"), names(parse("# note\n\na.B | row | why\r\nc.D | row | why\n")));
    }

    private static List<String> names(List<Entry> entries) {
        return entries.stream().map(Entry::name).toList();
    }

    private static List<Entry> parse(String text) {
        List<Entry> entries = new ArrayList<>();
        for (String line : text.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
            String[] parts = trimmed.split("\\s\\|\\s", 3);
            if (parts.length != 3) throw new IllegalStateException("A line of monitor-hooks.txt needs "
                    + "'class | row | why': " + line);
            entries.add(new Entry(parts[0].trim(), parts[1].trim(), parts[2].trim()));
        }
        return entries;
    }

    private static List<Entry> list() {
        try (InputStream in = MonitorHooksTest.class.getResourceAsStream("/platform/monitor-hooks.txt")) {
            if (in == null) throw new IllegalStateException("Missing test resource /platform/monitor-hooks.txt");
            return parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The two source roots of the tree: Satchel's shared folder, and the line folder this test runs in. */
    private static List<Path> roots() {
        Path project = Path.of("").toAbsolutePath();
        Path line = project.resolve("src/main/java");
        Path shared = project.resolveSibling("shared").resolve("src/main/java");
        if (!Files.isDirectory(line)) {
            throw new IllegalStateException("Cannot find the line folder's src/main/java from " + project
                    + ": run the test from the line project's directory");
        }
        if (!Files.isDirectory(shared)) {
            throw new IllegalStateException("Cannot find Satchel's shared src/main/java at " + shared);
        }
        return List.of(shared, line);
    }
}
