package com.arryn.frontiermode.keeper;

import com.arryn.frontiermode.boss.BossAPI;
import com.arryn.frontiermode.boss.common.fixture.BossFixture;
import com.arryn.frontiermode.boss.common.fixture.BossRecord;
import com.arryn.frontiermode.keeper.common.fixture.KeeperFixture;
import com.arryn.frontiermode.keeper.common.fixture.KeeperRecord;
import com.arryn.frontiermode.keeper.common.fixture.PadRecord;
import com.arryn.frontiermode.keeper.server.PadBuilder;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.guts.ScopeInfo;
import com.arryn.satchel.common.jig.level.LevelScope;
import com.arryn.satchel.common.trinket.Ticking;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.world.level.Level;

import java.util.Optional;

/**
 * Turns a pad's veins dark once no living Keeper stands on it: after a defeat, a forced defeat or a deleted boss, and
 * for a pad that was unloaded at the time, once it loads. Server only.
 */
// see wiki frontiermode/architecture/keeper/pad § Veins
final class PadVeins implements Ticking {

    private static final int PERIOD_TICKS = 20;

    private int ticks;

    @Override
    public void onTickAfter(ScopeInfo info) {
        if (!Satchel.isServer() || ticks++ % PERIOD_TICKS != 0) {
            return;
        }
        LevelScope scope = info.scopeAs();
        Level level = scope.level();
        Optional<KeeperFixture> keepers = KeeperAPI.keepers(level);
        Optional<BossFixture> bosses = BossAPI.bosses(level);
        // Without the boss records every Keeper would read as dead.
        if (keepers.isEmpty() || bosses.isEmpty()) {
            return;
        }
        for (PadRecord pad : keepers.get().pads()) {
            if (!pad.lit() || held(keepers.get(), bosses.get(), pad) || !level.hasChunksAt(pad.min(), pad.max())) {
                continue;
            }
            PadBuilder.setLit(level, pad, false);
            keepers.get().setPadLit(pad.center(), false);
            OUT.debug("[Keeper] PadVeins: pad at " + pad.center() + " gone dark");
        }
    }

    private static boolean held(KeeperFixture keepers, BossFixture bosses, PadRecord pad) {
        return keepers.all().stream()
                .filter(keeper -> keeper.platformBuilt() && keeper.platformPos().equals(pad.center()))
                .map(KeeperRecord::bossId)
                .anyMatch(id -> bosses.get(id).map(BossRecord::alive).orElse(false));
    }
}
