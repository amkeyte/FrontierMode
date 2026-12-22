package com.arryn.frontiermode.structure;

import com.arryn.frontiermode.structure.common.CairnRules;
import com.arryn.frontiermode.structure.common.fixture.CairnFixture;
import com.arryn.frontiermode.structure.common.fixture.CairnRecord;
import com.arryn.satchel.common.jig.guts.ScopeInfo;
import com.arryn.satchel.common.jig.level.LevelScope;
import com.arryn.satchel.common.trinket.Ticking;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;

import java.util.Optional;

/**
 * A Cairn now and then pings by itself, so a player passing nearby may hear it and look: the sound alone, with no
 * stream, so it says nothing about the boss. Once a second each placed Cairn whose cap is loaded and still there has
 * one chance in {@link CairnRules#chimeSeconds()} of sounding.
 */
final class CairnChime implements Ticking {

    private static final int PERIOD_TICKS = 20;

    private final RandomSource random = RandomSource.create();

    private int ticks;

    @Override
    public void onTickAfter(ScopeInfo info) {
        if (ticks++ % PERIOD_TICKS != 0) {
            return;
        }
        int wait = CairnRules.chimeSeconds();
        if (wait <= 0) {
            return;
        }
        LevelScope scope = info.scopeAs();
        Level level = scope.level();
        Optional<CairnFixture> fixture = StructureAPI.cairnFixture(level);
        if (fixture.isEmpty()) {
            return;
        }
        for (CairnRecord record : fixture.get().all()) {
            if (!record.placed() || random.nextInt(wait) != 0) {
                continue;
            }
            BlockPos capPos = record.anchorPos().above(CairnPlacer.PILLAR_HEIGHT);
            if (level.isLoaded(capPos) && level.getBlockState(capPos).is(StructureRegisters.CAIRN_CAP.get())) {
                CairnPulse.ping(level, capPos);
            }
        }
    }
}
