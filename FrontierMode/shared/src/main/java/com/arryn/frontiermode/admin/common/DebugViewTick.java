package com.arryn.frontiermode.admin.common;

import com.arryn.frontiermode.admin.client.AdminView;
import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.border.common.fixture.Border;
import com.arryn.frontiermode.border.common.fixture.BordersCrudFacet;
import com.arryn.frontiermode.border.common.fixture.BordersInfoFacet;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.guts.ScopeInfo;
import com.arryn.satchel.common.jig.host.HostJigs;
import com.arryn.satchel.common.jig.player.PlayerScope;
import com.arryn.satchel.common.trinket.Ticking;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The debug view's tick and all of its state, on the client player host, so the state ends with the client's player
 * scope: a quit, a new world and a join to a server each start with the view off, and a change of dimension or a
 * respawn keeps it. The draw classes in each line folder read what it holds through {@link AdminView}:
 * <ul>
 * <li>the on/off flag, and the mobs it has shown a name tag on;</li>
 * <li>this tick's marked mobs with a role each ({@code AdminViewMarkers});</li>
 * <li>each living entity's last health reading, and the damage of the local player's own hits on show, each with the
 * ticks it has left ({@code AdminViewHits});</li>
 * <li>the Borders of the player's current level ({@code AdminViewRings}), read from Border's published facets once they
 * are ready, and again when the player's level changes, when the facet's revision changes, or while there are
 * none.</li>
 * </ul>
 *
 * <p>Each client tick, while the view is on, all of it is brought up to date. Turning the view off is noticed on the
 * next tick, which puts back the name tags it touched and clears the rest. A player who no longer has permission level
 * 2 has it turned off the same way.
 *
 * <p>This class names only common types, and calls {@link AdminView}'s static methods from its method bodies: a
 * contribution names its class at mod init on every side, and a dedicated server must never load a client-only type
 * through it.
 */
// see wiki frontiermode/architecture/admin-tools § Debug view
public final class DebugViewTick implements Ticking {

    // Whether the view is on. Default off, and a field of this Trinket, so it is not persisted and ends with the scope.
    private boolean on;

    private int ticksOn;

    // Entities this view has shown a name tag on, weakly held, so turning it off can put them back.
    private final Set<Entity> touched = Collections.newSetFromMap(new WeakHashMap<>());

    // This tick's marked mobs and their roles, weakly held; rebuilt every tick while on.
    private final Map<Mob, Role> marked = new WeakHashMap<>();

    // Each living entity's health as of the tick before, weakly held; cleared when the view goes off, so turning it on
    // never replays an old hit.
    private final Map<LivingEntity, Float> readings = new WeakHashMap<>();

    // The hit numbers on show, one per entity, weakly held.
    private final Map<LivingEntity, Hit> hits = new WeakHashMap<>();

    /** The damage of one of the player's hits and the ticks it has left on show. */
    public static final class Hit {

        private final float amount;
        private int ticksLeft;

        public Hit(float amount, int ticksLeft) {
            this.amount = amount;
            this.ticksLeft = ticksLeft;
        }

        public float amount() {
            return amount;
        }

        public int ticksLeft() {
            return ticksLeft;
        }

        /** Counts one tick off. */
        public void tick() {
            ticksLeft--;
        }

        /** Whether it still has ticks left on show. */
        public boolean onShow() {
            return ticksLeft > 0;
        }
    }

    // The rings' cache: the level it was read from, the Border revision it was read at, and that level's Borders.
    private Level ringLevel;
    private long ringRevision;
    private List<Border> rings = List.of();

    /**
     * The debug view of {@code player}'s scope; empty while Satchel or the player's scope isn't ready. Render or
     * client tick thread.
     */
    public static Optional<DebugViewTick> of(Player player) {
        if (!Satchel.isReady()) {
            return Optional.empty();
        }
        return Satchel.trinket(HostJigs.PLAYER_HOST, new PlayerScope(player), DebugViewTick.class);
    }

    /** Whether the view is on. */
    public boolean isOn() {
        return on;
    }

    /** Turns the view on or off; the next tick notices an off. */
    public void set(boolean value) {
        on = value;
        ticksOn = 0;
    }

    /** The mobs to mark this frame and their roles; empty while the view is off. */
    public Map<Mob, Role> marked() {
        return Collections.unmodifiableMap(marked);
    }

    /** The hit numbers to draw this frame; empty while the view is off. */
    public Map<LivingEntity, Hit> hits() {
        return on ? Collections.unmodifiableMap(hits) : Map.of();
    }

    /** The Borders of {@code level} to draw rings for; empty while the view is off or none are read for it. */
    public List<Border> rings(Level level) {
        return on && level == ringLevel ? rings : List.of();
    }

    @Override
    public void onAttach(ScopeInfo info) {
        OUT.debug("[Admin] DebugViewTick attached to " + info.debugName());
    }

    @Override
    public void onTickAfter(ScopeInfo info) {
        if (!on) {
            clearRings();
            readings.clear();
            hits.clear();
            if (!touched.isEmpty() || !marked.isEmpty()) {
                for (Entity entity : touched) {
                    entity.setCustomNameVisible(false);
                }
                touched.clear();
                marked.clear();
            }
            return;
        }
        PlayerScope scope = info.scopeAs();
        Player player = scope.player();
        if (!player.hasPermissions(2)) {
            on = false;
            OUT.debug("[Admin] onTickAfter(): view turned off, the player no longer has permission level 2");
            return;
        }
        readRings(player.level());
        AdminView.mark(player.level(), marked, touched);
        AdminView.trackHits(player, readings, hits);
        if (++ticksOn % 100 == 1) {
            OUT.debug("[Admin] DebugViewTick: " + marked.size() + " mob(s) marked on " + player.level().getClass().getSimpleName());
        }
    }

    // Reads the cache again when the level or the Border revision has changed, or while it is empty. A level whose
    // facets are not ready yet shows no rings, never another level's.
    private void readRings(Level level) {
        if (level != ringLevel) {
            clearRings();
        }
        Optional<BordersInfoFacet> ready = BorderAPI.INFO(level).filter(BordersInfoFacet::isReady);
        if (ready.isEmpty()) {
            return;
        }
        long revision = ready.get().revision();
        if (level == ringLevel && revision == ringRevision && !rings.isEmpty()) {
            return;
        }
        BorderAPI.CRUD(level).map(BordersCrudFacet::all).ifPresent(borders -> {
            rings = List.copyOf(borders);
            ringLevel = level;
            ringRevision = revision;
        });
    }

    private void clearRings() {
        ringLevel = null;
        ringRevision = 0;
        rings = List.of();
    }
}
