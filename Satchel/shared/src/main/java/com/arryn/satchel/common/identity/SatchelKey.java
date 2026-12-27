package com.arryn.satchel.common.identity;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;

/**
 * A typed name for something Satchel holds. The {@link #id} is worked out from the {@link #name}, so the same
 * name gives the same id on both sides and in every session. Two keys are equal when they are the same kind
 * of key with the same id.
 *
 * @param <T> the type of what the key names
 */
public abstract class SatchelKey<T> {

    /** The id the name gives. Saved data and network messages use it. */
    public final UUID id;

    /** The name, such as {@code mymod:boss_bundle}. */
    public final String name;

    /** The class of what the key names. */
    public final Class<T> type;

    /**
     * For a key that already has an id.
     *
     * @throws IllegalStateException if {@code id} is not the one {@code name} gives
     * @throws IllegalArgumentException if the name is null or blank
     */
    protected SatchelKey(UUID id, String name, Class<T> type) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = validateName(name);
        this.type = Objects.requireNonNull(type, "type");

        UUID expected = deriveUuid(this.name);
        if (!this.id.equals(expected)) {
            throw new IllegalStateException(
                    getClass().getSimpleName() +
                            " identity mismatch: name=\"" + name +
                            "\" derives UUID=" + expected +
                            " but stored UUID=" + id
            );
        }
    }

    /**
     * A key whose id comes from its name.
     *
     * @throws IllegalArgumentException if the name is blank
     */
    protected SatchelKey(String name, Class<T> type) {
        this(deriveUuid(name), name, type);
    }

    // ---------------------------------------------------------------------
    // Narrowing / typing
    // ---------------------------------------------------------------------

    /** The id {@code name} gives: the same for the same name, always. */
    public static UUID deriveUuid(String name) {
        return UUID.nameUUIDFromBytes(
                name.getBytes(StandardCharsets.UTF_8)
        );
    }

    /**
     * Returns {@code name} as it is.
     *
     * @throws IllegalArgumentException if it is null or blank
     */
    protected static String validateName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("SatchelKey name must be non-null and non-blank");
        }
        return name;
    }

    // ---------------------------------------------------------------------
    // Utilities
    // ---------------------------------------------------------------------

    /** This key as a {@code keyType}, or the empty key if it is not one. */
    public final <K extends SatchelKey<?>> K as(Class<K> keyType) {
        if (this.isEmpty()) {
            return EmptySatchelKey.instance();
        }
        if (keyType.isInstance(this)) {
            return keyType.cast(this);
        }
        return EmptySatchelKey.instance();
    }

    /** Whether this is the empty key. */
    public boolean isEmpty() {
        return false;
    }

    @Override
    public final int hashCode() {
        return id.hashCode();
    }

    @Override
    public final boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || o.getClass() != getClass()) return false;
        SatchelKey<?> other = (SatchelKey<?>) o;
        return id.equals(other.id);
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() +
                "[id=" + id +
                ", name=\"" + name + "\"" +
                ", scopeType=" + type.getSimpleName() +
                ']';
    }

    /**
     * Refuses the empty key.
     *
     * @param context where the key was needed, for the message
     * @throws IllegalStateException if this is the empty key
     */
    public final void requirePresent(String context) {
        if (isEmpty()) {
            throw new IllegalStateException(
                    "Missing SatchelKey in " + context
            );
        }
    }
}
