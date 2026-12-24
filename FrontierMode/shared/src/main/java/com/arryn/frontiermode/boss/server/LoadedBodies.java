package com.arryn.frontiermode.boss.server;

import com.arryn.frontiermode.boss.BossBodyJoining;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/** The bodies in a level now that carry a boss's id: the roster's first look, for one that joined before it stood. */
public final class LoadedBodies {

    private LoadedBodies() {
    }

    /** Every mob in {@code level} that a {@link BossBodyJoining} would have been posted for. Server only. */
    public static List<Mob> in(Level level) {
        List<Mob> bodies = new ArrayList<>();
        // Only the server's type lists every entity.
        for (Entity entity : ((ServerLevel) level).getAllEntities()) {
            if (entity instanceof Mob mob && BossBodyJoining.passes(mob)) {
                bodies.add(mob);
            }
        }
        return bodies;
    }
}
