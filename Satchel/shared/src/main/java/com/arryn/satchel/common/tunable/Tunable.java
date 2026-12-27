package com.arryn.satchel.common.tunable;

import java.lang.StackWalker.StackFrame;

/**
 * A dev-only balance-tuning value -- not a long-lived object to hold onto. Construct one fresh
 * wherever you need the current value (a cheap map lookup underneath); self-registers with {@link
 * TunableManager} at construction, backed by its mod's CSV, which a developer hand-edits and diffs across saves
 * (loaded at game start and before each server, written as each server stops, and changed at
 * runtime only through the {@code /satchel tunables} commands -- see {@link TunableManager}).
 * A mod whose classes construct these says so once, through {@link TunableManager#registerMod}.
 *
 * <p>
 * <b>Convention, not enforced here:</b> a {@code Tunable} should be constructed inside a module's
 * own Rules class (e.g. {@code FeralRules}). Outside one is a smell.
 *
 * <p>
 * The registry key is {@code CallingClassName:name}, not the bare {@code name} passed in --
 * derived from the caller's own class via a single shallow {@link StackWalker} frame. This is what
 * makes two unrelated Rules classes coincidentally choosing the same short name a non-issue: they
 * land on different keys automatically, no cross-call-site check needed. It's class-level only,
 * not class+method -- reusing a name for two different things <em>within</em> the same class is
 * trusted not to happen, not guarded against.
 *
 * <p>
 * Redeclaring an existing name with a different {@code min}/{@code max} (whether the mismatch is
 * against a value loaded from the CSV or against an earlier registration this same session)
 * throws -- either fix the code to match the csv's intent, or fix/delete the csv row. {@code
 * default} is write-only: recorded for a human comparing the written-out CSV against current code,
 * never read back or validated.
 */
public final class Tunable {

    private static final StackWalker WALKER = StackWalker.getInstance();

    private final TunableType type;
    private final Object resolvedValue;

    /**
     * A decimal Tunable.
     *
     * @param name its name within the calling class
     * @param min the lowest value allowed
     * @param max the highest value allowed
     * @param def the value when the file sets none
     */
    public Tunable(String name, float min, float max, float def) {
        this.type = TunableType.FLOAT;
        this.resolvedValue = TunableManager.register(callerClass(name), name, type, min, max, def);
    }

    /**
     * A whole-number Tunable.
     *
     * @param name its name within the calling class
     * @param min the lowest value allowed
     * @param max the highest value allowed
     * @param def the value when the file sets none
     */
    public Tunable(String name, int min, int max, int def) {
        this.type = TunableType.INT;
        this.resolvedValue = TunableManager.register(callerClass(name), name, type, min, max, def);
    }

    /**
     * A text Tunable, which has no range.
     *
     * @param name its name within the calling class
     * @param def the value when the file sets none
     */
    public Tunable(String name, String def) {
        this.type = TunableType.STRING;
        this.resolvedValue = TunableManager.register(callerClass(name), name, type, null, null, def);
    }

    /**
     * The value, as of when this was constructed.
     *
     * @throws IllegalStateException if this is not a decimal Tunable
     */
    public float floatValue() {
        requireType(TunableType.FLOAT);
        return (Float) resolvedValue;
    }

    /**
     * The value, as of when this was constructed.
     *
     * @throws IllegalStateException if this is not a whole-number Tunable
     */
    public int intValue() {
        requireType(TunableType.INT);
        return (Integer) resolvedValue;
    }

    /**
     * The value, as of when this was constructed.
     *
     * @throws IllegalStateException if this is not a text Tunable
     */
    public String stringValue() {
        requireType(TunableType.STRING);
        return (String) resolvedValue;
    }

    private void requireType(TunableType expected) {
        if (type != expected) {
            throw new IllegalStateException("Tunable is " + type + ", not " + expected);
        }
    }

    /** The full name of the class that called the constructor: its simple name goes into the key, its package
     * says which mod the row belongs to. */
    private static String callerClass(String name) {
        return WALKER.walk(frames -> frames.skip(2).findFirst())
                .map(StackFrame::getClassName)
                .orElseThrow(() -> new IllegalStateException("Tunable '" + name + "': couldn't resolve calling class"));
    }
}
