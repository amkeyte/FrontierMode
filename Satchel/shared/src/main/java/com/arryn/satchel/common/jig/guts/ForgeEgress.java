package com.arryn.satchel.common.jig.guts;

import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.UUID;

/**
 * The side-resolved lookup abstraction that lets {@code MobJig}'s sweep ask "does this UUID
 * resolve to a live entity in this level" without caring which side it's on. Mirrors the existing
 * {@code ScopeEngine}/{@code ASatchelFoundationBooter#engine()} precedent exactly -- one
 * interface, one implementation per side, chosen at foundation boot -- rather than inventing a
 * second mechanism for side divergence.
 *
 * <p>
 * Deliberately {@code Entity}-typed, not {@code Mob}-typed: this is a general "resolve a UUID in
 * a level" capability, not something {@code MobJig}-specific, so it lives in {@code
 * common/jig/guts/} beside {@code ScopeEngine} rather than in {@code common/jig/mob/}. {@code
 * MobJig} (the only caller today) narrows the result to {@code Mob} itself after the fact.
 *
 * <p>
 * Reached via {@link LogicalFoundation#egress()} directly, not through {@code booter()} --
 * {@code LogicalFoundation.booter()} is private, and this interface's whole reason for existing
 * is to give side-agnostic callers like {@code MobJig} a path that never needs it.
 */
// see RM_SAT_022, SAT_038
@PlatformBound(reason = "egress")
public interface ForgeEgress {

    /** The entity with this id in {@code level}, or empty if it is not there now. */
    Optional<Entity> getEntity(Level level, UUID uuid);

    /**
     * A second, deliberately level-independent lookup -- {@link #getEntity} needs the caller to
     * already know which {@link Level} to look in, which doesn't fit a player: unlike a tracked
     * mob, a player can be in any dimension at any moment, and the caller (e.g.
     * {@code PlayerScope}) has no cached reference left to ask "which level are you in right now"
     * once this is the only resolution path -- that's the whole point. Server-side, this reaches
     * the online-player list directly (global, not per-level); client-side, it's a UUID check
     * against the one local player. Not folded into {@link #getEntity}'s own signature: a
     * {@code null}/sentinel {@code Level} for "search everywhere" would be a worse interface than
     * a second, honestly-named method.
     */
    // see SAT_071
    Optional<Player> getPlayer(UUID uuid);

    /**
     * The levels this side currently has, for a search that asks every one (the mob jig's sweep):
     * every loaded level server-side, the one local level client-side (none before the client has
     * joined one).
     */
    Iterable<Level> levels();
}
