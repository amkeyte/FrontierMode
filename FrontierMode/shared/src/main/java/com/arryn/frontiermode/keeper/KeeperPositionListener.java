package com.arryn.frontiermode.keeper;

import com.arryn.frontiermode.boss.BossAPI;
import com.arryn.frontiermode.boss.common.fixture.BossRecord;
import com.arryn.frontiermode.effects.server.EffectsAPI;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

/**
 * A Keeper's arrival, in the tick its position commits: a harmless bolt of lightning strikes there, and the players in
 * the level are told a Keeper waits. A listener on {@link com.arryn.frontiermode.boss.BossPositionListeners},
 * registered in {@link KeeperModule#init()}, so the base lifecycle announces nothing of its own. A position commits
 * once, so a Keeper that returns after a loss has neither.
 */
// see wiki frontiermode/architecture/keeper/creation § The arrival
final class KeeperPositionListener {

    private KeeperPositionListener() {
    }

    /**
     * The line says nothing about where: a client is not told a boss's position. The first Keeper of a world, with none
     * defeated yet, gets "An Amethyst Keeper waits..." and no bolt; any later one gets "A new Amethyst Keeper
     * waits...", and a bolt if entities tick at its position.
     */
    static void onBossPositioned(Level level, BossRecord record) {
        if (!KeeperKind.KEY.equals(record.kind()) || level.isClientSide) {
            return;
        }
        boolean first = BossAPI.bosses(level).map(fixture -> fixture.all().stream().allMatch(BossRecord::alive))
                .orElse(false);
        if (!first) {
            EffectsAPI.showLightning(level, record.position());
        }
        Component message = Component.translatable(first
                ? "message.frontiermode.keeper_waits_first"
                : "message.frontiermode.keeper_waits_next");
        for (var player : level.players()) {
            player.sendSystemMessage(message);
        }
    }
}
