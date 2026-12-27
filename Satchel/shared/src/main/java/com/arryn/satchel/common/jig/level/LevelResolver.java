package com.arryn.satchel.common.jig.level;

import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.identity.WorldIdentityContext;
import com.arryn.satchel.common.jig.guts.SatchelException;
import net.minecraft.world.level.Level;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;

/** Turns a level into its {@link LevelScope} and that scope's UUID. */
public final class LevelResolver {

    private LevelResolver() {}

    /**
     * A new scope for {@code source}, or null if it is not a {@link Level} or Satchel is not ready on this
     * side yet. On a client that means the world's identity has not arrived; Satchel offers the level again
     * once it has.
     */
    public static LevelScope resolveScope(Object source) {
        Objects.requireNonNull(source, "source");

        if (!(source instanceof Level level)) {
            return null;
        }

        // isReady() gate (RM_SAT_019 world-identity token, generalized): defer recognizing this
        // source until Satchel.isReady() for this side -- on the client that means the token
        // hasn't been received yet. Returning null here reuses this method's existing
        // "unrecognized source" contract rather than let determineUUID() throw
        // SatchelException.NotReady; introduceSource() treats a null resolveScope result as "no
        // jig recognizes this source," the right degraded behavior for this window --
        // ClientLifecycle.tick re-triggers introduceSource() once ready (see
        // reannounceLevelIfTokenJustArrived).
        //
        // Server never actually returns null here: ServerLifecycle.levelLoaded binds the token before
        // introducing any source, so isReady() is always true by the time this runs server-side.
        if (!Satchel.isReady()) {
            return null;
        }

        return new LevelScope(level);
    }

    /** The kind of source this resolver takes: {@code Level}. */
    public static Class<Level> scppeType(){
        return Level.class;
    }

    /**
     * Deterministic UUID for a level scope -- dimension key folded with the bound world-identity
     * token. The one real implementation: {@link LevelScope}'s constructor calls this directly
     * ({@code super(LevelResolver.determineUUID(level))}) rather than duplicating the formula
     * itself, and {@code LevelJigConfig.createPresets()} binds it as the {@code uuidDeterminer}.
     *
     * <p>
     * Reached directly by {@code LevelScope}'s constructor and instance-level
     * {@code determineUUID(Object)} override, and indirectly via {@code LevelJig.determineUUID} --
     * itself called by nothing live, kept correct rather than deleted since it's a real
     * {@code @Override} satisfying {@code SatchelJig}'s contract.
     *
     * @throws SatchelException.NotReady if the world-identity token isn't bound yet for this side.
     *         {@code Satchel.isReady()} is the proactive check to avoid ever hitting this.
     */
    // see RM_SAT_019
    public static UUID determineUUID(Object source) {
        if (!(source instanceof Level level)) {
            throw new IllegalStateException(
                    "LevelJig source must be a Level, got: "
                            + source.getClass().getName()
            );
        }

        UUID token = WorldIdentityContext.current().orElseThrow(() ->
                new SatchelException.NotReady(
                        "LevelScope requested for " + level.dimension().location()
                                + " before the world-identity token is bound"
                )
        );

        String dimensionKey = level.dimension().toString();
        return UUID.nameUUIDFromBytes(
                (token + ":" + dimensionKey).getBytes(StandardCharsets.UTF_8)
        );
    }
}
