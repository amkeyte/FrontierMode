package com.arryn.satchel.common.jig.guts;

import com.arryn.satchel.common.bundle.SatchelBundle;
import com.arryn.satchel.common.identity.BundleKey;
import com.arryn.satchel.common.jig.config.JigBundles;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;

/**
 * Satchel-internal execution engine for bundle backends.
 *
 * This interface defines *how* backend operations are executed,
 * not *when* or *why* they occur.
 *
 * Implementations are side-specific but this interface is not.
 */
public interface ScopeEngine extends IJigConfigurable {

    /**
     * Adds the bundles a jig declares.
     *
     * @throws IllegalStateException if the schema is frozen, or a bundle's key is already declared
     */
    void registerBundleSchema(JigBundles.Schema<?> schema);

    /** Refuses any further declarations. */
    void freezeBundleSchema();

    /** The scope's bundle for {@code key}, or empty if it has none. */
    <B extends SatchelBundle> Optional<B> ask(
            ScopeInfoImpl info,
            BundleKey<B> key
    );

    /**
     * The scope's bundle for {@code key}.
     *
     * @throws SatchelException.BundleNotFound if it has none
     */
    <T extends SatchelBundle> T get(
            ScopeInfoImpl info,
            BundleKey<T> key
    );

    /**
     * Resolve or create a bundle instance for the given scopeInfo + key.
     *
     * Server implementations perform:
     *  - persistence hydration
     *  - scopeLifecycle sequencing
     *
     * Client implementations perform:
     *  - bundle construction only
     */

    <B extends SatchelBundle> B create(
            ScopeInfoImpl info,
            BundleKey<B> key
    );
    /**
     * Called once per onJigTick (or equivalent observation point).
     *
     * Server implementations flush dirty state.
     * Client implementations are expected to no-op.
     */
    void onExecutionPulse(ScopeInfoImpl info);

    /** Ticks each of the scope's bundles that is active. */
    void onJigTick(ScopeInfoImpl info);

    /**
     * Scope is being unloaded.
     *
     * Server implementations flush + destroy bundles.
     * Client implementations clear storage.
     */
    void unload(ScopeInfoImpl info);

    /**
     * Sends this scope's networked bundles to one player, who has just joined its audience.
     *
     * Server implementations send. Client implementations do nothing.
     */
    // see SAT_144
    default void pushTo(ScopeInfoImpl info, Player player) {
    }
}
