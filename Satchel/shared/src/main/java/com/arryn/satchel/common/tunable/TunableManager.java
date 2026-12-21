package com.arryn.satchel.common.tunable;

import com.arryn.satchel.common.platform.SatchelEnvironment;
import com.arryn.satchel.common.util.out.OUT;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;

/**
 * Registry and persistence for {@link Tunable}. Each mod that has Tunables says so once, through {@link
 * #registerMod}, and owns a file of its own. Touches no Forge event itself: {@link #load} runs from Satchel's common
 * setup, once per game and before any world exists, so a {@code Tunable} read during world creation sees the files,
 * and again from {@code ServerLifecycle} just before each server starts, so a file edited between two worlds of one
 * game isn't overwritten. {@code ServerLifecycle} calls {@link #save} as each server stops. The files are
 * instance-wide ({@code config/}), not per world.
 *
 * <p>
 * Single global registry, not side-scoped like {@code LogicalFoundation} -- balance numbers have no client-side
 * value. The maps are plain and unsynchronized: the first load runs on the main thread during common setup, before
 * any server thread exists, and everything after it runs on the server thread. Only {@link #registerMod} is
 * synchronized, because the loader may construct mods in parallel.
 *
 * <p>
 * <b>The running registry is the truth.</b> Values are loaded and the whole registry is written back as each server
 * stops; in between, the {@code /satchel tunables} commands change it: {@link #tune} sets one value, {@link #reset}
 * returns one row or one class's rows to their defaults, {@link #reload} replaces values (all, one row, or one
 * class's rows) from the live files, and {@link #write} saves them without stopping. A change is seen by the next
 * {@link Tunable} construction -- every consumer constructs fresh at each read -- and never by a value already
 * consumed. Mid-session, a bad value or file row is refused and nothing changes; only {@link #load} treats a bad row
 * as a crash.
 *
 * <p>
 * <b>Shipped file and live file.</b> A mod's two files share one relative path, {@code satchel-tunables/<modid>.csv}.
 * The <em>live file</em> under the config folder is the one this class reads and writes at runtime. The <em>shipped
 * file</em> is a read-only copy in that mod's own resources, carried in its jar. If the live file is missing, the
 * shipped rows become the live file. If it exists, each key merges by this rule: shipped-only rows are added;
 * live-only rows are kept; a row in both whose live value still equals its {@code shipped} column (never
 * hand-edited) adopts the whole shipped row; a hand-edited row (or one with no recorded {@code shipped}) keeps the
 * live row. Either way {@code shipped} is then set to the shipped file's value.
 *
 * <p>
 * The key space is shared by every mod, so a command names a row without naming its mod. One key belongs to one mod.
 */
public final class TunableManager {

    private static final String DIR = "satchel-tunables";
    private static final String HEADER = "name,type,min,max,default,value,shipped";
    private static final int COLUMNS = 7;

    /** Mod id to the mod's root package with a trailing dot, so that a prefix test is a package test. */
    private static final Map<String, String> MODS = new TreeMap<>();

    /** Insertion-ordered: rows loaded at start keep their file's order; a name first registered this session is
     * appended (see {@link #loadedKeys}, used to sort only the newly-appended rows at write time). */
    private static final Map<String, TunableRecord> REGISTRY = new LinkedHashMap<>();

    /** Each row's mod id, the file the row is written to. A row constructed before the first load has none. */
    private static final Map<String, String> OWNERS = new HashMap<>();

    /** Snapshot of {@link #REGISTRY}'s keys right after load -- tells "was in a file" from "registered this
     * session" for write-time ordering. */
    private static Set<String> loadedKeys = Set.of();

    /** The folder holding the live files. {@code null} until the first load. */
    private static Path liveDir;

    /** Keys changed by {@link #tune} or {@link #reset} since the last load, {@link #write}, or reload of that key --
     * what a reload of that key would discard. */
    private static final Set<String> UNSAVED = new HashSet<>();

    /** Keys some {@link Tunable} has been constructed for since the last load -- the rows whose {@code def} is the
     * running code's own default. Any other row's {@code def} is the file's record of it, which may predate the
     * current code. */
    private static final Set<String> CONSTRUCTED = new HashSet<>();

    private TunableManager() {}

    /* =============================================================
     * Mods
     * ========================================================== */

    /**
     * Says that the mod {@code modId} has Tunables: every class in the package of {@code root}, or below it, belongs
     * to that mod. Call once, from the mod's constructor. A registration after the first load, a second one of a mod
     * id, and a root package that is, holds or sits inside another mod's are programming errors and throw.
     */
    public static synchronized void registerMod(String modId, Class<?> root) {
        Objects.requireNonNull(modId, "modId");
        Objects.requireNonNull(root, "root");
        if (liveDir != null) {
            throw new IllegalStateException("Tunables: mod '" + modId + "' registered after the files were loaded."
                    + " Register from the mod's constructor.");
        }
        if (MODS.containsKey(modId)) {
            throw new IllegalStateException("Tunables: mod '" + modId + "' is already registered.");
        }
        String prefix = root.getPackageName() + ".";
        MODS.forEach((otherId, otherPrefix) -> {
            if (prefix.startsWith(otherPrefix) || otherPrefix.startsWith(prefix)) {
                throw new IllegalStateException("Tunables: the root package of mod '" + modId + "' ("
                        + root.getPackageName() + ") overlaps that of mod '" + otherId + "'.");
            }
        });
        MODS.put(modId, prefix);
    }

    /** The mod whose root package holds {@code className}. */
    private static String modOf(String className, String key) {
        for (Map.Entry<String, String> mod : MODS.entrySet()) {
            if (className.startsWith(mod.getValue())) return mod.getKey();
        }
        throw new IllegalStateException("Tunable '" + key + "': no registered mod holds " + className
                + ". Call TunableManager.registerMod from the mod's constructor.");
    }

    /* =============================================================
     * Registration (called from Tunable's constructors)
     * ========================================================== */

    static Object register(String className, String name, TunableType type, Object min, Object max, Object def) {
        String key = className.substring(className.lastIndexOf('.') + 1) + ":" + name;
        if (type != TunableType.STRING && !inRange(type, min, max, def)) {
            throw new IllegalStateException(
                    "Tunable '" + key + "': default " + def + " outside [" + min + "," + max + "]"
            );
        }

        // Before the first load a construction belongs to no file, and needs no mod.
        String modId = liveDir == null ? null : modOf(className, key);

        CONSTRUCTED.add(key);
        TunableRecord existing = REGISTRY.get(key);
        if (existing == null) {
            REGISTRY.put(key, new TunableRecord(type, min, max, def, def, null));
            if (modId != null) OWNERS.put(key, modId);
            return def;
        }

        String owner = OWNERS.get(key);
        if (modId != null && owner != null && !owner.equals(modId)) {
            throw new IllegalStateException("Tunable '" + key + "' is claimed by two mods: '" + owner + "' and '"
                    + modId + "'. Rename one of the classes or one of the values.");
        }

        if (!existing.sameShape(new TunableRecord(type, min, max, def, def, null))) {
            throw new IllegalStateException(
                    "Tunable '" + key + "' redeclared with a different shape -- recorded "
                            + existing.type() + " [" + existing.min() + "," + existing.max() + "], code declared "
                            + type + " [" + min + "," + max + "]. Fix the code to match the csv's intent, "
                            + "or fix/delete the csv row."
            );
        }

        // Shape matches -- refresh the reference-only default, keep the resolved value.
        REGISTRY.put(key, new TunableRecord(type, min, max, def, existing.value(), existing.shipped()));
        return existing.value();
    }

    private static boolean inRange(TunableType type, Object min, Object max, Object val) {
        return switch (type) {
            case FLOAT -> (Float) min <= (Float) val && (Float) val <= (Float) max;
            case INT -> (Integer) min <= (Integer) val && (Integer) val <= (Integer) max;
            case STRING -> true;
        };
    }

    /* =============================================================
     * Load -- common setup, and before each server starts
     * ========================================================== */

    /**
     * Reads every registered mod's shipped and live file into a fresh registry, merging per the rule above, and
     * writes at once any live file that wasn't there. A bad row, or a key two mods claim, throws -- at common setup
     * that is a mod-loading error. Nothing is lost by re-reading before a server starts: the previous server's stop
     * already wrote the registry.
     */
    public static void load() {
        load(SatchelEnvironment.configDir(),
                modId -> SatchelEnvironment.modResource(modId, DIR, modId + ".csv"));
    }

    /** {@link #load()} against a given config folder and source of shipped files. */
    static void load(Path configDir, Function<String, Optional<Path>> shippedFiles) {
        REGISTRY.clear();
        OWNERS.clear();
        UNSAVED.clear();
        CONSTRUCTED.clear();
        liveDir = configDir.resolve(DIR);

        List<String> missingLive = new ArrayList<>();
        for (String modId : MODS.keySet()) {
            Optional<Path> shippedPath = shippedFiles.apply(modId).filter(Files::exists);
            Map<String, TunableRecord> shipped = shippedPath.map(TunableManager::readFile).orElseGet(Map::of);
            boolean liveExists = Files.exists(livePath(modId));
            Map<String, TunableRecord> live = liveExists ? readFile(livePath(modId)) : Map.of();
            if (!liveExists) missingLive.add(modId);

            merge(shipped, live, liveExists).forEach((key, row) -> {
                String owner = OWNERS.putIfAbsent(key, modId);
                if (owner != null) {
                    throw new IllegalStateException("Tunable '" + key + "' is claimed by the files of two mods: '"
                            + owner + "' and '" + modId + "'.");
                }
                REGISTRY.put(key, row);
            });
            OUT.info("[Tunables] load(): " + modId + " -- " + (liveExists ? "merged " : "seeded live file from ")
                    + shipped.size() + " shipped row(s)");
        }

        loadedKeys = Set.copyOf(REGISTRY.keySet());
        OUT.info("[Tunables] load(): " + MODS.size() + " mod(s), registry now holds " + REGISTRY.size() + " row(s)");

        // A fresh live file is written straight away so it exists even if this run never stops cleanly.
        missingLive.forEach(TunableManager::writeLive);
    }

    /** One mod's rows: the live rows in their own file order, then the shipped-only rows. */
    private static Map<String, TunableRecord> merge(
            Map<String, TunableRecord> shipped, Map<String, TunableRecord> live, boolean liveExists) {
        Map<String, TunableRecord> merged = new LinkedHashMap<>();
        live.forEach((key, liveRow) -> {
            TunableRecord shippedRow = shipped.get(key);
            if (shippedRow == null) {
                merged.put(key, liveRow);
                return;
            }
            boolean untouched = liveRow.shipped() != null && Objects.equals(liveRow.value(), liveRow.shipped());
            merged.put(key, (untouched ? shippedRow : liveRow).withShipped(shippedRow.value()));
        });

        // Shipped file order when there's no live file to sort against, alphabetical when appending to an existing
        // one, matching the write-time rule for new rows.
        List<String> shippedOnly = new ArrayList<>();
        for (String key : shipped.keySet()) if (!live.containsKey(key)) shippedOnly.add(key);
        if (liveExists) shippedOnly.sort(null);
        for (String key : shippedOnly) {
            TunableRecord shippedRow = shipped.get(key);
            merged.put(key, shippedRow.withShipped(shippedRow.value()));
        }
        return merged;
    }

    private static Path livePath(String modId) {
        return liveDir.resolve(modId + ".csv");
    }

    private static Map<String, TunableRecord> readFile(Path path) {
        try {
            return parseRows(Files.readAllLines(path), String.valueOf(path.getFileName()));
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed reading " + path, ex);
        }
    }

    /** Skips the header line; blank lines ignored. A bad row throws, naming its file and line. */
    private static Map<String, TunableRecord> parseRows(List<String> lines, String fileName) {
        Map<String, TunableRecord> rows = new LinkedHashMap<>();
        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.isBlank()) continue;
            String[] cols = line.split(",", -1);
            try {
                rows.put(cols[0], parseRow(cols));
            } catch (RuntimeException ex) {
                throw new IllegalStateException(
                        "Tunable csv " + fileName + " line " + (i + 1) + " ('" + cols[0] + "'): " + ex.getMessage(), ex);
            }
        }
        return rows;
    }

    private static TunableRecord parseRow(String[] cols) {
        if (cols.length != COLUMNS) {
            throw new IllegalStateException("expected " + COLUMNS + " columns (" + HEADER + "), found " + cols.length);
        }
        String name = cols[0];
        TunableType type = TunableType.valueOf(cols[1]);
        String shippedText = cols[6];

        Object min, max, def, value, shipped;
        switch (type) {
            case FLOAT -> {
                min = Float.parseFloat(cols[2]);
                max = Float.parseFloat(cols[3]);
                def = Float.parseFloat(cols[4]);
                value = Float.parseFloat(cols[5]);
                shipped = shippedText.isEmpty() ? null : Float.parseFloat(shippedText);
            }
            case INT -> {
                min = Integer.parseInt(cols[2]);
                max = Integer.parseInt(cols[3]);
                def = Integer.parseInt(cols[4]);
                value = Integer.parseInt(cols[5]);
                shipped = shippedText.isEmpty() ? null : Integer.parseInt(shippedText);
            }
            default -> {
                min = null;
                max = null;
                def = cols[4];
                value = cols[5];
                shipped = shippedText.isEmpty() ? null : shippedText;
            }
        }

        if (type != TunableType.STRING && !inRange(type, min, max, value)) {
            throw new IllegalStateException(
                    "Tunable '" + name + "': csv value " + value + " outside its own declared [" + min + "," + max + "]"
            );
        }

        return new TunableRecord(type, min, max, def, value, shipped);
    }

    /* =============================================================
     * Runtime -- the /satchel tunables commands
     * ========================================================== */

    /** Every registered name: each row loaded at start, plus any code registered since. */
    public static Set<String> names() {
        return Set.copyOf(REGISTRY.keySet());
    }

    /** One row's current state, for chat. */
    public static TunableOutcome describe(String name) {
        if (liveDir == null) return TunableOutcome.notRunning();
        TunableRecord r = REGISTRY.get(name);
        if (r == null) return TunableOutcome.unknownName(name);

        String range = r.type() == TunableType.STRING ? "" : " [" + r.min() + ", " + r.max() + "]";
        String shipped = r.shipped() == null ? "none" : String.valueOf(r.shipped());
        return TunableOutcome.ok(name + " = " + r.value() + " (" + r.type() + range + "; default "
                + r.def() + ", shipped " + shipped + ")" + (UNSAVED.contains(name) ? " -- unsaved" : ""));
    }

    /**
     * Sets one row's running value from its text form, checked against the row's registered type
     * and range exactly as construction checks it. Works on a row no code has constructed yet --
     * its shape is known from the file.
     */
    public static TunableOutcome tune(String name, String rawValue) {
        if (liveDir == null) return TunableOutcome.notRunning();
        TunableRecord r = REGISTRY.get(name);
        if (r == null) return TunableOutcome.unknownName(name);

        Object value;
        try {
            value = switch (r.type()) {
                case FLOAT -> Float.parseFloat(rawValue.trim());
                case INT -> Integer.parseInt(rawValue.trim());
                case STRING -> rawValue;
            };
        } catch (NumberFormatException ex) {
            return TunableOutcome.rejected("'" + rawValue + "' is not a valid " + r.type() + ".");
        }
        if (r.type() == TunableType.STRING) {
            // One unquoted csv cell per value: a comma or line break would split the row.
            if (rawValue.contains(",") || rawValue.contains("\n") || rawValue.contains("\r")) {
                return TunableOutcome.rejected("A string tunable can't contain a comma or line break.");
            }
        } else if (!inRange(r.type(), r.min(), r.max(), value)) {
            return TunableOutcome.rejected(value + " is outside " + name + "'s range [" + r.min() + ", " + r.max() + "].");
        }

        Object previous = r.value();
        REGISTRY.put(name, r.withValue(value));
        UNSAVED.add(name);
        OUT.info("[Tunables] tune(): " + name + " = " + value + " (was " + previous + ")");
        return TunableOutcome.ok(name + " = " + value + " (was " + previous + "). Unsaved: kept until"
                + " /satchel tunables write or server stop, and a saved value ships in the mod's next jar.");
    }

    /**
     * Re-reads the live files and applies the rows {@code target} selects: {@code null} for every row,
     * {@code "Class:*"} for one class's rows, or one exact name. Every mod's file must parse, and every selected row
     * must keep its mod, type and range; otherwise nothing changes. Only values are taken from a file -- a row's
     * shape is fixed for the session. Rows no file holds (registered by code this session) are left as they are.
     * Unsaved tunes on the selected rows are discarded.
     */
    public static TunableOutcome reload(String target) {
        if (liveDir == null) return TunableOutcome.notRunning();

        Map<String, TunableRecord> selected = new LinkedHashMap<>();
        Map<String, String> selectedOwners = new HashMap<>();
        for (String modId : MODS.keySet()) {
            Map<String, TunableRecord> file;
            try {
                file = readFile(livePath(modId));
            } catch (RuntimeException ex) {
                return TunableOutcome.rejected("Couldn't read " + modId + ".csv: " + ex.getMessage() + ".");
            }
            for (Map.Entry<String, TunableRecord> entry : file.entrySet()) {
                String key = entry.getKey();
                if (!selects(target, key)) continue;
                String owner = OWNERS.getOrDefault(key, selectedOwners.get(key));
                if (owner != null && !owner.equals(modId)) {
                    return TunableOutcome.rejected(key + " is in " + modId + ".csv and belongs to mod '" + owner + "'.");
                }
                selected.put(key, entry.getValue());
                selectedOwners.put(key, modId);
            }
        }
        if (selected.isEmpty()) {
            return TunableOutcome.notInFile("No live file holds a row matching '" + target + "'.");
        }

        List<String> misshapen = new ArrayList<>();
        for (Map.Entry<String, TunableRecord> entry : selected.entrySet()) {
            TunableRecord existing = REGISTRY.get(entry.getKey());
            if (existing != null && !existing.sameShape(entry.getValue())) misshapen.add(entry.getKey());
        }
        if (!misshapen.isEmpty()) {
            return TunableOutcome.rejected(misshapen.size() + " row(s) changed type or range in the files ("
                    + String.join(", ", misshapen.subList(0, Math.min(3, misshapen.size())))
                    + (misshapen.size() > 3 ? ", ..." : "") + "); a shape change needs a restart.");
        }

        int changed = 0;
        int added = 0;
        int discarded = 0;
        for (Map.Entry<String, TunableRecord> entry : selected.entrySet()) {
            String key = entry.getKey();
            TunableRecord fileRow = entry.getValue();
            TunableRecord existing = REGISTRY.get(key);
            if (existing == null) {
                REGISTRY.put(key, fileRow);
                OWNERS.put(key, selectedOwners.get(key));
                added++;
                continue;
            }
            if (!Objects.equals(existing.value(), fileRow.value())) {
                changed++;
                if (UNSAVED.contains(key)) discarded++;
            }
            REGISTRY.put(key, existing.withValue(fileRow.value()));
            UNSAVED.remove(key);
        }

        String summary = "Reloaded " + selected.size() + " row(s): " + changed + " changed, " + added + " added, "
                + discarded + " unsaved tune(s) discarded.";
        OUT.info("[Tunables] reload(" + (target == null ? "all" : target) + "): " + summary);
        return TunableOutcome.ok(summary);
    }

    /**
     * Sets the rows {@code target} selects -- one exact name, or {@code "Class:*"} -- back to their
     * default. Deliberately no "every row" form. A row's default is the running code's own once
     * code has constructed it this session; before that it is the file's recorded default, which
     * may be older than the code, and the outcome says how many rows that applies to. A default
     * outside its row's range (a hand-edited file) refuses the whole reset.
     */
    public static TunableOutcome reset(String target) {
        if (liveDir == null) return TunableOutcome.notRunning();
        Objects.requireNonNull(target, "target");

        List<String> keys = new ArrayList<>();
        for (String key : REGISTRY.keySet()) if (selects(target, key)) keys.add(key);
        if (keys.isEmpty()) return TunableOutcome.unknownName(target);

        List<String> outOfRange = new ArrayList<>();
        for (String key : keys) {
            TunableRecord r = REGISTRY.get(key);
            if (r.type() != TunableType.STRING && !inRange(r.type(), r.min(), r.max(), r.def())) outOfRange.add(key);
        }
        if (!outOfRange.isEmpty()) {
            return TunableOutcome.rejected(outOfRange.size() + " row(s) have a default outside their range ("
                    + String.join(", ", outOfRange.subList(0, Math.min(3, outOfRange.size())))
                    + (outOfRange.size() > 3 ? ", ..." : "") + ").");
        }

        int changed = 0;
        int fromFile = 0;
        for (String key : keys) {
            TunableRecord r = REGISTRY.get(key);
            if (!CONSTRUCTED.contains(key)) fromFile++;
            if (Objects.equals(r.value(), r.def())) continue;
            REGISTRY.put(key, r.withValue(r.def()));
            UNSAVED.add(key);
            changed++;
        }

        String summary = "Reset " + keys.size() + " row(s) to default: " + changed + " changed"
                + (fromFile == 0 ? "." : "; " + fromFile + " not read by code yet this session, so their"
                + " default is the file's record and may be older than the code.")
                + (changed == 0 ? "" : " Unsaved until /satchel tunables write or server stop.");
        OUT.info("[Tunables] reset(" + target + "): " + summary);
        return TunableOutcome.ok(summary);
    }

    private static boolean selects(String target, String key) {
        if (target == null) return true;
        if (target.endsWith(":*")) return key.startsWith(target.substring(0, target.length() - 1));
        return key.equals(target);
    }

    /** Writes the whole registry to the live files now, as server stop would. */
    public static TunableOutcome write() {
        if (liveDir == null) return TunableOutcome.notRunning();
        try {
            save();
        } catch (UncheckedIOException ex) {
            return TunableOutcome.rejected("Couldn't write the live files: " + ex.getMessage() + ".");
        }
        int saved = UNSAVED.size();
        UNSAVED.clear();
        String summary = "Wrote " + REGISTRY.size() + " row(s) to " + MODS.size() + " file(s) in " + DIR + " ("
                + saved + " unsaved tune(s) saved).";
        OUT.info("[Tunables] write(): " + summary);
        return TunableOutcome.ok(summary);
    }

    /* =============================================================
     * Write -- as each server stops
     * ========================================================== */

    /** Writes the whole registry back, each row to its own mod's live file. */
    public static void save() {
        if (liveDir == null) return;
        MODS.keySet().forEach(TunableManager::writeLive);
    }

    private static void writeLive(String modId) {
        List<String> lines = new ArrayList<>();
        lines.add(HEADER);

        for (Map.Entry<String, TunableRecord> entry : REGISTRY.entrySet()) {
            if (loadedKeys.contains(entry.getKey()) && modId.equals(OWNERS.get(entry.getKey()))) {
                lines.add(formatRow(entry.getKey(), entry.getValue()));
            }
        }

        for (String key : new TreeSet<>(REGISTRY.keySet())) {
            if (!loadedKeys.contains(key) && modId.equals(OWNERS.get(key))) {
                lines.add(formatRow(key, REGISTRY.get(key)));
            }
        }

        Path live = livePath(modId);
        try {
            Files.createDirectories(liveDir);
            Files.write(live, lines);
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed writing " + live, ex);
        }
    }

    private static String formatRow(String name, TunableRecord r) {
        String min = r.min() == null ? "" : String.valueOf(r.min());
        String max = r.max() == null ? "" : String.valueOf(r.max());
        String shipped = r.shipped() == null ? "" : String.valueOf(r.shipped());
        return String.join(",", name, r.type().name(), min, max, String.valueOf(r.def()), String.valueOf(r.value()), shipped);
    }

    /** Forgets every mod and row, so a test starts as a game does before any mod is constructed. */
    static synchronized void resetForTest() {
        MODS.clear();
        REGISTRY.clear();
        OWNERS.clear();
        UNSAVED.clear();
        CONSTRUCTED.clear();
        loadedKeys = Set.of();
        liveDir = null;
    }
}
