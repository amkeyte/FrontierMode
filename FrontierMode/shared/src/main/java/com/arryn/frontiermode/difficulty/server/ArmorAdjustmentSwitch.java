package com.arryn.frontiermode.difficulty.server;

import com.arryn.frontiermode.difficulty.common.ArmorSwitchSet;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.guts.ScopeInfo;
import com.arryn.satchel.common.jig.host.HostJigs;
import com.arryn.satchel.common.jig.level.LevelScope;
import com.arryn.satchel.common.trinket.Trinket;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.server.MinecraftServer;

import java.util.Optional;

/**
 * The {@code /admin debug armor-adjustment} switch: a field, default on, of a server Trinket on the level host, so
 * it ends with its scope and the next server start has armor adjustment on. It is looked up through the Overworld's
 * scope, so there is one for the whole world. Off does for every use what Peaceful does: no reading is taken and no
 * hit is divided, and a reading already held stays held.
 */
// see wiki frontiermode/architecture/difficulty § The armor adjustment switch
public final class ArmorAdjustmentSwitch implements Trinket {

    private boolean on = true;

    @Override
    public void onAttach(ScopeInfo info) {
        OUT.debug("[Difficulty] ArmorAdjustmentSwitch attached to " + info.debugName());
    }

    /** Whether armor adjustment applies. A switch that cannot be found reads as on. */
    static boolean isOn(MinecraftServer server) {
        return of(server).map(found -> found.on).orElse(true);
    }

    /** Sets the switch; {@link ArmorSwitchSet#NOT_AVAILABLE} when it cannot be found. */
    static ArmorSwitchSet set(MinecraftServer server, boolean value) {
        Optional<ArmorAdjustmentSwitch> found = of(server);
        found.ifPresent(switchFound -> switchFound.on = value);
        return found.isPresent() ? ArmorSwitchSet.SET : ArmorSwitchSet.NOT_AVAILABLE;
    }

    private static Optional<ArmorAdjustmentSwitch> of(MinecraftServer server) {
        if (!Satchel.isReady()) {
            return Optional.empty();
        }
        return Satchel.trinket(HostJigs.LEVEL_HOST, new LevelScope(server.overworld()), ArmorAdjustmentSwitch.class);
    }
}
