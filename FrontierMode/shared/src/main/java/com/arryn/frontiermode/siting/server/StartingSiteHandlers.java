package com.arryn.frontiermode.siting.server;

import com.arryn.frontiermode.core.FrontierIds;
import com.arryn.frontiermode.core.server.FrontierServerLine;
import com.arryn.frontiermode.siting.WorldSpawnChoosing;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/**
 * Answers {@link WorldSpawnChoosing}: once, as a brand-new Overworld picks its spawn and before any player exists, it
 * runs the search, claims the spawn (which also cancels vanilla's own choice) and places the bonus chest vanilla would
 * have. The first Border is centered on the world's spawn, so it follows. An existing world never fires the event.
 *
 * <p>A throw from the search is a programming error and crashes world creation: nothing here catches it.
 */
// see wiki frontiermode/architecture/siting § When it runs
public final class StartingSiteHandlers {

    private static final ResourceLocation BONUS_CHEST = FrontierIds.of("minecraft", "bonus_chest");

    private StartingSiteHandlers() {
    }

    public static void onWorldSpawnChoosing(WorldSpawnChoosing event) {
        OUT.debug("[Siting] WorldSpawnChoosing reached its consumer");
        if (!(event.level() instanceof ServerLevel level)) {
            return;
        }

        BlockPos site = StartingSite.search(level);
        event.claimSpawn(site);
        if (event.bonusChestRequested()) {
            // Claiming skips vanilla's bonus chest too, so it is placed here, as vanilla does.
            placeBonusChest(level, site);
        }
    }

    private static void placeBonusChest(ServerLevel level, BlockPos site) {
        FrontierServerLine.configuredFeature(level, BONUS_CHEST)
                .ifPresentOrElse(
                        feature -> feature.place(
                                level, level.getChunkSource().getGenerator(), level.getRandom(), site),
                        () -> OUT.warn("[Siting] no bonus_chest feature registered -- the bonus chest is skipped."));
    }
}
