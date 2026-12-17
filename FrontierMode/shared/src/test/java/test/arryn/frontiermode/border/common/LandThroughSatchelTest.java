package test.arryn.frontiermode.border.common;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Border Pregeneration, Land is generated through Satchel: a source-text guard on {@code .getChunk(} and
 * {@code .getChunkAt(} in FrontierMode's shared code (the second is the first at a block position). A call that
 * generates holds the server thread until the chunk exists, so code that may reach a chunk nobody has built asks the
 * Land Builder first. Every such call is on the authorized list below or fails here. The guard cannot see an implicit load (a block read at a position nobody loaded), so it narrows the rule and
 * does not prove it.
 */
class LandThroughSatchelTest {

    /**
     * The calls that may stay, each a file and, after a {@code #}, the one method it may be in (the whole file when
     * there is none): {@code SitingAPI.groundAt}'s own read, which loads a chunk its caller knows is on disk; the starting
     * site, the one place that generates in the call, measured before any player exists and before any request could be
     * open; forced materialization; and the used-ground read of a column {@code groundAt} has just loaded, which both
     * of {@code hazardScore}'s callers pass it.
     */
    private static final List<String> AUTHORIZED = List.of(
            "SitingRules.java#groundAt",
            "SitingRules.java#usedGroundPenalty",
            "StartingSite.java",
            "BossRoster.java#forceMaterialize");

    private static final Pattern CALL = Pattern.compile("\\.getChunk(?:At)?\\(");
    private static final Pattern METHOD = Pattern.compile(
            "^ {4}(?! )(?:(?:public|private|protected|static|final|synchronized|abstract)\\s+)*[\\w<>\\[\\],.? ]+\\s+(\\w+)\\s*\\(.*");

    @Test
    void no_getChunk_call_in_shared_is_off_the_authorized_list() {
        List<String> offenders = offenders(read(sharedRoot()));
        assertTrue(offenders.isEmpty(), () -> "These call getChunk or getChunkAt, which holds the server thread until the chunk is built. "
                + "Ask Satchel for the land first (Border Pregeneration, Land is generated through Satchel):\n"
                + String.join("\n", offenders));
    }

    @Test
    void every_authorized_call_is_still_there_so_the_list_cannot_go_stale() {
        Map<String, String> sources = read(sharedRoot());
        for (String entry : AUTHORIZED) {
            String file = entry.contains("#") ? entry.substring(0, entry.indexOf('#')) : entry;
            String method = entry.contains("#") ? entry.substring(entry.indexOf('#') + 1) : null;
            boolean found = false;
            for (Map.Entry<String, String> source : sources.entrySet()) {
                if (!source.getKey().endsWith("/" + file)) continue;
                for (Call call : calls(source.getValue())) {
                    found |= method == null || method.equals(call.method());
                }
            }
            assertTrue(found, "the authorized entry " + entry + " has no getChunk or getChunkAt call, so it comes off the list");
        }
    }

    @Test
    void a_call_in_a_file_that_is_not_listed_is_found() {
        Map<String, String> sources = Map.of("x/Other.java", "class Other {\n    void f(Level l) {\n        l.getChunk(1, 2);\n    }\n}\n");
        assertEquals(1, offenders(sources).size());
    }

    @Test
    void a_getChunkAt_call_in_a_file_that_is_not_listed_is_found() {
        Map<String, String> sources = Map.of("x/Other.java",
                "class Other {\n    void f(Level l, BlockPos p) {\n        l.getChunkAt(p);\n    }\n}\n");
        assertEquals(1, offenders(sources).size());
    }

    @Test
    void a_call_in_a_listed_file_but_another_method_is_found() {
        Map<String, String> sources = Map.of("x/SitingRules.java",
                "class SitingRules {\n    static void groundAt(Level l) {\n        l.getChunk(1, 2);\n    }\n\n"
                        + "    static void other(Level l) {\n        l.getChunk(3, 4);\n    }\n}\n");
        List<String> offenders = offenders(sources);
        assertEquals(1, offenders.size());
        assertTrue(offenders.get(0).contains("other"), offenders.get(0));
    }

    @Test
    void a_listed_file_with_no_method_named_allows_every_call_in_it() {
        Map<String, String> sources = Map.of("x/StartingSite.java",
                "class StartingSite {\n    static void a(Level l) {\n        l.getChunk(1, 2);\n    }\n}\n");
        assertTrue(offenders(sources).isEmpty());
    }

    @Test
    void a_mention_in_a_comment_is_not_a_call() {
        Map<String, String> sources = Map.of("x/Other.java",
                "class Other {\n    // l.getChunk(1, 2) would generate\n    /** {@code level.getChunk(x, z)} too */\n"
                        + "    void f() {\n        /* l.getChunk(1, 2); */\n    }\n}\n");
        assertFalse(offenders(sources).stream().anyMatch(s -> s.contains("Other")), "a comment was read as a call");
    }

    private record Call(int line, String method) {
    }

    private static List<String> offenders(Map<String, String> sources) {
        List<String> offenders = new ArrayList<>();
        for (Map.Entry<String, String> source : sources.entrySet()) {
            for (Call call : calls(source.getValue())) {
                if (!authorized(source.getKey(), call.method())) {
                    offenders.add(source.getKey() + ":" + call.line() + " in " + call.method());
                }
            }
        }
        return offenders;
    }

    private static boolean authorized(String path, String method) {
        for (String entry : AUTHORIZED) {
            String file = entry.contains("#") ? entry.substring(0, entry.indexOf('#')) : entry;
            String only = entry.contains("#") ? entry.substring(entry.indexOf('#') + 1) : null;
            if (path.endsWith("/" + file) && (only == null || only.equals(method))) {
                return true;
            }
        }
        return false;
    }

    /** Every {@code .getChunk(} or {@code .getChunkAt(} call in a file's code, comments left out, with the line and the method it is in. */
    private static List<Call> calls(String source) {
        String code = withoutComments(source);
        String[] lines = code.split("\r?\n", -1);
        List<Call> calls = new ArrayList<>();
        for (int i = 0; i < lines.length; i++) {
            if (!CALL.matcher(lines[i]).find()) continue;
            String method = "(no method)";
            for (int j = i; j >= 0; j--) {
                Matcher m = METHOD.matcher(lines[j]);
                if (m.matches()) {
                    method = m.group(1);
                    break;
                }
            }
            calls.add(new Call(i + 1, method));
        }
        return calls;
    }

    /** The source with each comment blanked and every line break kept, so a line number still means the same line. */
    private static String withoutComments(String source) {
        StringBuilder out = new StringBuilder();
        Matcher block = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL).matcher(source);
        int last = 0;
        while (block.find()) {
            out.append(source, last, block.start());
            out.append(block.group().replaceAll("[^\\n]", ""));
            last = block.end();
        }
        out.append(source.substring(last));
        return out.toString().replaceAll("//[^\\n]*", "");
    }

    /** Every source file under {@code shared}'s main tree, by path with {@code /} separators. */
    private static Map<String, String> read(Path root) {
        Map<String, String> sources = new TreeMap<>();
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".java"))::iterator) {
                sources.put(file.toString().replace('\\', '/'), Files.readString(file));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        assertFalse(sources.isEmpty(), "no source found under " + root + ", so the guard checked nothing");
        return sources;
    }

    /**
     * {@code shared}'s {@code src/main/java}, found as the platform check finds it: Gradle runs a test in a project
     * directory (a line folder, or {@code shared} itself), and an IDE may run it from the repository root.
     */
    private static Path sharedRoot() {
        Path here = Path.of("").toAbsolutePath();
        for (Path candidate : List.of(
                here.resolveSibling("shared").resolve("src/main/java"),
                here.resolve("src/main/java"),
                here.resolve("FrontierMode/shared/src/main/java"))) {
            if (Files.isDirectory(candidate)
                    && candidate.getParent().getParent().getParent().getFileName().toString().equals("shared")) {
                return candidate;
            }
        }
        throw new IllegalStateException("Cannot find FrontierMode's shared src/main/java from " + here);
    }
}
