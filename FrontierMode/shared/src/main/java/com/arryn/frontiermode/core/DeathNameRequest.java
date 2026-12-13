package com.arryn.frontiermode.core;

import net.minecraft.world.entity.Mob;

import java.util.Objects;
import java.util.Optional;

/**
 * A question put to every module on the bus: "what is this mob called in a death line?"
 * (wiki/frontiermode/architecture/core.md § Death lines). A module that added the mob answers with a translation key
 * whose one argument is the mob's type name; no answer leaves vanilla's line.
 *
 * <p>Not a module event: it has no native Forge event, so it does not extend {@code ModuleSignal}. Server thread only.
 */
public final class DeathNameRequest {

    private final Mob mob;
    private String key;

    public DeathNameRequest(Mob mob) {
        this.mob = Objects.requireNonNull(mob, "mob");
    }

    /** The mob a death line may name. */
    public Mob mob() {
        return mob;
    }

    /** Names the mob with {@code translationKey}. A second answer keeps the first. */
    public void answer(String translationKey) {
        Objects.requireNonNull(translationKey, "translationKey");
        if (key == null) {
            key = translationKey;
        }
    }

    /** The key a module answered with; empty if none did. */
    public Optional<String> answered() {
        return Optional.ofNullable(key);
    }
}
