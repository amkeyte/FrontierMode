package com.arryn.frontiermode.boss.server;

import com.arryn.frontiermode.boss.Boss;
import com.arryn.frontiermode.effects.server.BossBarHandle;
import com.arryn.frontiermode.effects.server.EffectsAPI;
import com.arryn.satchel.common.jig.guts.ScopeInfo;
import com.arryn.satchel.common.jig.mob.MobScope;
import com.arryn.satchel.common.trinket.Ticking;
import com.arryn.satchel.common.tunable.Tunable;
import com.arryn.satchel.common.util.Ids;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * A boss's health bar, on or off per kind: the Keeper subscribes it only for a milestone Keeper. Each tick, a player
 * holding the boss's kill credit -- their hit, projectile, or tamed pet -- starts watching, if they are alive and in
 * the boss's level; a viewer stops {@code bossBarLingerTicks} after they last held it, or at once if they die,
 * disconnect, or leave the level. The one audience that exists is the credited players. Nobody sees it while the body
 * is in {@link Boss#inStasis stasis}: the game forgets who hit a mob last only as the mob ticks, so the credit, and the
 * bar, would never run out.
 *
 * <p>The bar and its viewers are this ability's own state, and live and die with the mob's scope: a respawned boss is a
 * new entity with a fresh scope and a fresh bar, and the bar goes away for everyone when the scope detaches.
 */
// see wiki frontiermode/architecture/boss/abilities § Health bar
public final class HealthBar implements Ticking {

    private final Boss boss;

    // The bar's title, which the kind supplies at subscribe.
    private final String title;

    // Created on the first viewer; null until then.
    private BossBarHandle healthBar;
    // Viewing player -> game time they last held the boss's kill credit.
    private final Map<UUID, Long> barViewers = new HashMap<>();

    public HealthBar(Boss boss, String title) {
        this.boss = boss;
        this.title = title;
    }

    @Override
    public void onTickAfter(ScopeInfo info) {
        MobScope scope = info.scopeAs();
        Mob mob = scope.mob();
        if (!(mob.level() instanceof ServerLevel level)) {
            return;
        }
        // How long a player keeps seeing the bar after they last held the boss's kill credit.
        int lingerTicks = new Tunable("bossBarLingerTicks", 1, 72000, 600).intValue();

        if (boss.inStasis() || !mob.isAlive()) {
            hide();
            return;
        }

        long now = level.getGameTime();
        // The game keeps the credit after its player has died, disconnected or left the level, and it names that same body:
        // a respawn or a new login makes another, which holds none until it hits the boss.
        if (mob.getKillCredit() instanceof Player credited && credited.isAlive() && credited.level() == level) {
            if (healthBar == null) {
                healthBar = EffectsAPI.createBossBar(Component.literal(title),
                        BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
            }
            if (barViewers.put(credited.getUUID(), now) == null) {
                healthBar.addPlayer(credited);
                OUT.debug("[Boss] onTickAfter(): showing bossId=" + Ids.shortId(boss.bossId()) + " to "
                        + credited.getGameProfile().getName());
            }
        }

        Iterator<Map.Entry<UUID, Long>> it = barViewers.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Long> viewer = it.next();
            Player player = level.getServer().getPlayerList().getPlayer(viewer.getKey());
            boolean stillWatching = player != null
                    && !player.isDeadOrDying()
                    && player.level() == level
                    && now - viewer.getValue() <= lingerTicks;
            if (!stillWatching) {
                healthBar.removePlayer(viewer.getKey());
                it.remove();
            }
        }

        if (healthBar != null) {
            healthBar.setProgress(mob.getHealth() / mob.getMaxHealth());
        }
    }

    /** The boss left (death, dismissal, unload): its bar goes with it, for everyone. */
    @Override
    public void onDetach(ScopeInfo info) {
        hide();
    }

    private void hide() {
        if (healthBar != null) {
            healthBar.removeAll();
        }
        barViewers.clear();
    }
}
