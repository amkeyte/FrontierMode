package com.arryn.satchel.server.land;

import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.land.LandBuilder;
import com.arryn.satchel.common.land.LandRequest;
import com.arryn.satchel.common.land.LandRules;
import com.arryn.satchel.common.land.LandWork;
import com.arryn.satchel.common.platform.SatchelEnvironment;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** {@link LandWork} on a running server: its levels, its clock and its bus. */
public final class ServerLandBuilder implements LandBuilder {

    private final LandWork work = new LandWork(Satchel::post);
    private final Map<Level, ServerGround> grounds = new HashMap<>();

    @Override
    public LandRequest request(Level level, List<ChunkPos> chunks) {
        return work.request(ground(level), chunks, true);
    }

    @Override
    public LandRequest requestUnchecked(Level level, List<ChunkPos> chunks) {
        return work.request(ground(level), chunks, false);
    }

    private ServerGround ground(Level level) {
        return grounds.computeIfAbsent(level, key -> new ServerGround((ServerLevel) key));
    }

    /** Chunks asked of the game and not yet collected. */
    public int onOrder() {
        return work.onOrder();
    }

    @Override
    public void tick() {
        work.tick(System.nanoTime(), SatchelEnvironment.tickHeadroomMillis(), LandRules.maxOnOrder());
    }

    @Override
    public void levelUnloaded(Level level) {
        ServerGround ground = grounds.remove(level);
        if (ground != null) work.close(ground);
    }

    @Override
    public void reset() {
        work.reset();
        grounds.clear();
    }
}
