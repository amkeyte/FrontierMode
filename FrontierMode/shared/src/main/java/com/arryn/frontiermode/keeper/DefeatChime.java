package com.arryn.frontiermode.keeper;

import com.arryn.frontiermode.keeper.common.ChimeQueue;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.guts.ScopeInfo;
import com.arryn.satchel.common.jig.level.LevelScope;
import com.arryn.satchel.common.trinket.Ticking;
import net.minecraft.world.level.Level;

/**
 * Plays the pings of a Keeper's fall that were queued for later: a Trinket on {@code KEEPER_JIG}'s tick that takes what
 * is due from the Keeper fixture and plays it. Server only: the jig is {@code BOTH}, so the Trinket exists on a client
 * too and returns there. It sits on the jig that holds the fixture, so a level where the fixture can be read is a level
 * where it ticks.
 */
// see wiki frontiermode/architecture/keeper/defeat § The fall: burst and chime
final class DefeatChime implements Ticking {

    @Override
    public void onTickAfter(ScopeInfo info) {
        if (!Satchel.isServer()) {
            return;
        }
        LevelScope scope = info.scopeAs();
        Level level = scope.level();

        KeeperAPI.keepers(level).ifPresent(keepers -> {
            for (ChimeQueue.Ping ping : keepers.takeDue(level.getGameTime())) {
                DefeatMoment.playPing(level, ping);
            }
        });
    }
}
