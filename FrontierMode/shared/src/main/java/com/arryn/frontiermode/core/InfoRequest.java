package com.arryn.frontiermode.core;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * A question put to every module on the bus: "what do you know about these subjects?". The poster (the
 * Inspect Stick, or {@code /boss info}) loads the subjects and posts the request through
 * {@link InfoPrinter}; each module with something to say has a consumer on its own ingress that adds a
 * finished string, built by its own formatter, and the printer prints the strings in the order they
 * arrived.
 *
 * <p>Not a module event: no loader event is behind it. Append-only and server thread only. A subject is
 * any object the poster loaded; a consumer tests whether it cares ({@code instanceof} for the types it
 * knows) and adds nothing for the rest.
 */
// see wiki frontiermode/architecture/admin-tools § The Info report
public final class InfoRequest {

    /** One string a module added about a subject. The work happens in {@code text}, once per report. */
    record Entry(Object subject, String source, Supplier<String> text) {
    }

    private final Level level;
    private final List<Object> subjects;
    private final Player asker;
    private final List<Entry> entries = new ArrayList<>();

    /** {@code asker} is the player who asked, null for none (the server console, a command block). */
    public InfoRequest(Level level, List<Object> subjects, Player asker) {
        this.level = Objects.requireNonNull(level, "level");
        this.subjects = List.copyOf(subjects);
        this.asker = asker;
    }

    /** The level the subjects are in. */
    public Level level() {
        return level;
    }

    /** The player who asked; empty for the server console or a command block. Armor lines read for them. */
    public Optional<Player> asker() {
        return Optional.ofNullable(asker);
    }

    /** What the poster loaded, in its own order: an entity, or a module's own record. */
    public List<Object> subjects() {
        return subjects;
    }

    /**
     * Adds a finished string about {@code subject}. {@code source} names the module and is used only in an
     * error line. {@code text} is evaluated once, on the server thread, when the report prints; a string
     * may hold several lines, and an empty or null answer adds no line. Any module may add any number.
     */
    public void add(Object subject, String source, Supplier<String> text) {
        Objects.requireNonNull(subject, "subject");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(text, "text");
        entries.add(new Entry(subject, source, text));
    }

    /** The strings added about {@code subject}, in arrival order. */
    List<Entry> entriesFor(Object subject) {
        List<Entry> found = new ArrayList<>();
        for (Entry entry : entries) {
            if (entry.subject() == subject) {
                found.add(entry);
            }
        }
        return Collections.unmodifiableList(found);
    }
}
