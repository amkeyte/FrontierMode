package com.arryn.satchel.common.identity;

import java.util.UUID;

/** The key that names nothing: {@link SatchelKey#as} answers it where a key is not of the kind asked for. */
public final class EmptySatchelKey extends SatchelKey<Object> {

    private static final EmptySatchelKey INSTANCE =
            new EmptySatchelKey();

    private EmptySatchelKey() {
        super(
                new UUID(0L, 0L),
                "<empty>",
                Object.class
        );
    }

    /**
     * The one empty key, typed as the caller wants it. Check {@link #isEmpty()} before using it as that type:
     * it is not one, and the first use that needs the real type fails.
     */
    @SuppressWarnings("unchecked")
    public static <T extends SatchelKey<?>> T instance() {
        return (T) INSTANCE;
    }

    @Override
    public boolean isEmpty() {
        return true;
    }

    @Override
    public String toString() {
        return "SatchelKey[EMPTY]";
    }
}
