package com.arryn.satchel.common.ingress;

import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.guts.LogicalFoundation;
import net.minecraft.world.entity.Mob;

import java.util.Objects;

/**
 * Satchel's event for vanilla deciding whether a mob despawns, posted before vanilla's own logic, on the server.
 * A consumer calls {@link #keep()} to keep the mob, or does nothing and vanilla decides.
 *
 * <p>
 * Keep means vanilla neither removes the mob for Peaceful nor despawns it for distance on this check, and the mob's
 * idle time starts again. It is not a lasting mark: vanilla asks again on the next tick, and so does this event. A keep
 * cannot be taken back by a later consumer, and it wins over another mod's wish to despawn the mob.
 *
 * <p>
 * A module hears it from {@code shared}, with no registration in a line folder, by declaring a consumer:
 * {@code declared.listenForAll(MobDespawnCheck.class, check -> ...)} on a {@link GlobalConsumers} registered for the
 * server. It comes for every mob, every tick, a mob's first tick included and before any mob scope exists for it, so a
 * consumer answers from what it can look up at once and does little else.
 *
 * <p>
 * A mob that overrides vanilla's check without calling it is not asked about. Vanilla's Wither is one, and is hooked
 * as well; the Ender Dragon never despawns, so there is nothing to keep it from.
 */
// see SAT_207
public final class MobDespawnCheck {

    private final Mob mob;
    private boolean kept;

    private MobDespawnCheck(Mob mob) {
        this.mob = mob;
    }

    /** The mob vanilla is about to decide about. */
    public Mob mob() {
        return mob;
    }

    /** Keeps the mob: vanilla's check is skipped for this tick. */
    public void keep() {
        kept = true;
    }

    /** Whether a consumer has kept the mob so far. */
    public boolean isKept() {
        return kept;
    }

    /**
     * Posts the check for {@code mob} and answers whether a consumer kept it. This is the call each line's hook makes at
     * the head of vanilla's check; a module listens for the event and never calls this. It answers {@code false}, which
     * leaves vanilla to decide, on a thread with no ready foundation and when nothing listens.
     */
    public static boolean keeps(Mob mob) {
        Objects.requireNonNull(mob, "mob");
        LogicalFoundation foundation = Satchel.peekFoundation();
        if (foundation == null || !foundation.isReady()) return false;
        if (!foundation.eventBus().hasSubscribers(MobDespawnCheck.class, null)) return false;

        MobDespawnCheck check = new MobDespawnCheck(mob);
        foundation.eventBus().post(check);
        return check.kept;
    }
}
