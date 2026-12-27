package com.arryn.satchel.client.lifecycle;

import com.arryn.satchel.Satchel;
import com.arryn.satchel.client.jig.guts.ClientFoundationBooter;
import com.arryn.satchel.common.identity.WorldIdentityContext;
import com.arryn.satchel.common.jig.guts.LogicalFoundation;
import com.arryn.satchel.common.jig.guts.LogicalSide;
import com.arryn.satchel.common.config.SatchelConfig;
import com.arryn.satchel.common.monitor.Monitor;
import com.arryn.satchel.common.monitor.MonitorHook;
import com.arryn.satchel.common.monitor.MonitorItem;
import com.arryn.satchel.common.net.ParcelInbox;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Mob;

import java.util.UUID;

/**
 * What the client's lifecycle does, and in what order, once the loader has said something happened --
 * {@code Level} sources (every jig kind whose config opts into {@code BOTH}) and {@code Player}
 * sources for {@code PlayerJig} consumers that do the same. {@code ClientForgeIngress} listens for the
 * loader's events; it reads the values out of each, applies the event's own guard ({@code instanceof},
 * the tick phase) and calls one method here with plain values. The ordering therefore lives in one
 * place that every line compiles.
 * <p>
 * Mirrors the server's {@code ServerLifecycle} but:
 * - tolerant of "no jigs installed / no jigs recognize this source"
 * - drives client-side foundation lifecycle pulses
 */
// see SAT_180, SAT_063
@MonitorHook(why = "opens an item around each of Satchel's own game events, and starts the client's tick")
public final class ClientLifecycle {

    private static final ClientFoundationBooter BOOTER =
            ClientFoundationBooter.INSTANCE();

    private static boolean INSTALLED = false;

    // RM_SAT_019: tracks the last world-identity token this class has already reacted to, so
    // the re-announce below (see tick) fires exactly once per token, not every tick.
    private static UUID lastAnnouncedWorldToken = null;

    private ClientLifecycle() {
    }

    /* =============================================================
     * Bootstrap
     * ========================================================== */

    /** A client level has begun to load: bind the thread and install the foundation, once. */
    public static void firstLevelLoad() {
        BOOTER.bindFoundation();
        ensureInstalled();
    }

    /* =============================================================
     * Scope discovery — LEVEL (client)
     * ========================================================== */

    /** Introduces {@code level} to every jig that takes levels on the client. */
    public static void levelLoaded(ClientLevel level) {
        BOOTER.bindFoundation();
        ensureInstalled();

        LogicalFoundation foundation = Satchel.require();

        // Introduce the LEVEL as a source.
        // Each jig independently decides whether it recognizes this source.
        MonitorItem item = foundation.item("levelLoaded");
        foundation.monitor().open(item);
        foundation.introduceSource(level);
        foundation.monitor().close(item);
    }

    /** Unloads each jig's scope for {@code level}. */
    public static void levelUnloaded(ClientLevel level) {
        BOOTER.bindFoundation();

        LogicalFoundation foundation = Satchel.require();

        // RM_SAT_014: same fix as the server -- introduceSource(level) here was a
        // no-op re-announcement, not a teardown. tryRemoveSource drives jig.onUnload(info) for
        // every jig that recognizes this source, tearing the scope down for real (FRO_016 was a
        // symptom of the missing call: a client jig's subscription survived past disconnect).
        MonitorItem item = foundation.item("levelUnloaded");
        foundation.monitor().open(item);
        foundation.tryRemoveSource(level);
        foundation.monitor().close(item);
    }

    /* =============================================================
     * World-identity token sync (RM_SAT_019)
     * ========================================================== */

    /** The client is leaving its world: reset the foundation, then clear what the world left behind. */
    public static void loggingOut() {
        // Every jig resets as the client leaves its world (SAT_122), ahead of the token clear below,
        // so a mob scope's Unloaded handlers still run in a ready foundation and nothing this world
        // held reaches the next one.
        BOOTER.bindFoundation();
        Satchel.foundationFor(LogicalSide.CLIENT).ifPresent(foundation -> {
            foundation.reset();

            // The loader posts the level's unload event for the client's level only after this one, when the token
            // below is already cleared: no level scope can be found then, and each would outlive its
            // world. The level unloads here instead, in a ready foundation and after the mobs, as on a
            // server stop. levelUnloaded then finds nothing.
            ClientLevel level = Minecraft.getInstance().level;
            if (level != null) foundation.tryRemoveSource(level);
        });

        // A parcel the client never drained must not reach a later world: a rejoined save has the same scope
        // ids, and a player scope's id is the same in every world.
        ParcelInbox.clear();

        // Session-scoped by design (see WorldIdentityContext's class docs) -- clear so a later
        // connection, to this server or a different one, never starts with a stale token left
        // over from before.
        WorldIdentityContext.clearClientToken();
        lastAnnouncedWorldToken = null;
    }

    /* =============================================================
     * Scope discovery — PLAYER (client, SAT_063)
     * ========================================================== */

    // Two separate listener methods hear LoggingIn/LoggingOut for two different concerns
    // (this section for PlayerJig scope discovery, loggingOut above for world-identity token
    // clearing) -- mirrors the server's own "one clearly-named place per concern" split between
    // introducePlayer and playerArrived.

    /** Introduces {@code player} to every jig that takes players on the client. */
    public static void introducePlayer(LocalPlayer player) {
        BOOTER.bindFoundation();
        ensureInstalled();

        LogicalFoundation foundation = Satchel.require();

        // No readiness defer window needed here -- see PlayerResolver.resolveScope's own doc
        // for why player-identity resolution doesn't depend on the world-identity token the way
        // LevelScope's does.
        MonitorItem item = foundation.item("playerIntroduced");
        foundation.monitor().open(item);
        foundation.introduceSource(player);
        foundation.monitor().close(item);
    }

    /** Unloads each jig's scope for {@code player}. */
    public static void removePlayer(LocalPlayer player) {
        BOOTER.bindFoundation();

        LogicalFoundation foundation = Satchel.require();
        MonitorItem item = foundation.item("playerRemoved");
        foundation.monitor().open(item);
        foundation.tryRemoveSource(player);
        foundation.monitor().close(item);
    }

    /* =============================================================
     * Mob scope teardown (SAT_123)
     * ========================================================== */

    /**
     * Unloads a mob's scope the moment the mob leaves the client's level, whether it died or walked
     * out of tracking range (which arrives as a discard): the same event-driven teardown the server
     * has. The interest, if any, stays. The listener runs at LOW priority, after other listeners have
     * seen the event.
     */
    public static void mobLeft(Mob mob) {
        if (!Satchel.isReady()) return;

        LogicalFoundation foundation = Satchel.require();
        MonitorItem item = foundation.item("mobLeft");
        foundation.monitor().open(item);
        foundation.mobLeft(mob);
        foundation.monitor().close(item);
    }

    /* =============================================================
     * Execution pulse
     * ========================================================== */

    /** One client tick, at its end. */
    public static void tick() {
        BOOTER.bindFoundation();
        ensureInstalled();

        // Exception path, per the isReady() gate below: this is what MAKES the client ready --
        // it must run every tick regardless, since it's the thing that detects the token
        // transitioning from absent to present and reacts to it.
        LogicalFoundation foundation = Satchel.require();
        Monitor monitor = foundation.monitor();

        // A client tick is never slow: its length is the frame rate's business, not the monitor's.
        if (SatchelConfig.MONITOR_ENABLED.get()) monitor.tickStarted(Long.MAX_VALUE, 0, false);

        MonitorItem reannounce = foundation.item("levelReannounced");
        monitor.open(reannounce);
        reannounceLevelIfTokenJustArrived();
        monitor.close(reannounce);

        // isReady() gate: no-op the actual jig tick pulse until Satchel is ready for this side.
        // Nothing meaningful would happen anyway (no scope has been registered yet if we're not
        // ready), but this makes "nothing ticks until Satchel is good" a real, enforced
        // guarantee rather than something that happens to be true because nothing's registered.
        if (!Satchel.isReady()) return;

        // Drive Satchel-internal execution.
        // This is where readiness convergence and lifecycle promotion occur.
        foundation.foundationLifecycle().pulse();
    }

    /**
     * levelLoaded() may have run before the S2cWorldIdentityToken packet arrived, in which case
     * LevelResolver.resolveScope() deferred (returned null) and no LevelJig ever recognized the
     * source -- introduceSource() is only ever called from level load/unload events, so without
     * this, that source would simply never be retried for the rest of the session.
     * introduceSource() is a safe, idempotent re-announcement when nothing's actually changed, so
     * re-calling it here once the token transitions from absent to present is cheap and correct.
     */
    // see RM_SAT_019, RM_SAT_014
    private static void reannounceLevelIfTokenJustArrived() {
        WorldIdentityContext.current().ifPresent(token -> {
            if (token.equals(lastAnnouncedWorldToken)) return;
            lastAnnouncedWorldToken = token;

            ClientLevel level = Minecraft.getInstance().level;
            if (level == null) {
                // No level loaded yet -- nothing to re-announce. That level's own
                // levelLoaded firing later will see the token already cached and resolve
                // correctly on the first attempt.
                return;
            }

            Satchel.require().introduceSource(level);
        });
    }

    /**
     * boot events may happen at unexpected times or out of order.
     */
    private static void ensureInstalled() {
        if (!INSTALLED) {
            BOOTER.installFoundation();
            INSTALLED = true;
        }
    }

}
