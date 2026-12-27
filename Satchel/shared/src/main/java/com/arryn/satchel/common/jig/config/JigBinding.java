package com.arryn.satchel.common.jig.config;

import com.arryn.satchel.common.jig.guts.SatchelScope;

import java.util.UUID;

/** The function types a {@link JigBindingConfig} takes. */
public final class JigBinding {

    private JigBinding() {}

    /** Finds the scope for a game object, such as a level, a player or a mob. */
    @FunctionalInterface
    public interface ScopeResolver<S extends SatchelScope> {
        /** The scope for {@code source}, or null if this jig has none for it. */
        S resolve(Object source);
    }


    /**
     * Derives a scope's id from the game object the scope is for. The same object must give the same id every
     * time.
     */
    @FunctionalInterface
    public interface UuidDerterminer<SRC> {
        /** The id of the scope for {@code source}. */
        UUID derive(SRC source);
    }
}
