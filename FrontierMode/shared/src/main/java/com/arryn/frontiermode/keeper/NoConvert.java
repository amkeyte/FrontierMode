package com.arryn.frontiermode.keeper;

import com.arryn.satchel.common.jig.guts.ScopeInfo;
import com.arryn.satchel.common.trinket.Trinket;

/**
 * A live Keeper never converts: a Zombie Keeper standing in water would otherwise become a Drowned that is not the
 * Keeper: its record, size, health bar and loot all belong to the old entity. Cancelling keeps it the Keeper; ordinary
 * mobs still convert. The Keeper kind subscribes it on the server. It hears {@link KeeperConversion}, a module event
 * scoped to the Keeper's mob scope. A conversion the loader does not announce first (a Skeleton freezing into a Stray)
 * is not covered.
 */
// see wiki frontiermode/architecture/keeper/stats § A live Keeper never converts
public final class NoConvert implements Trinket {

    @Override
    public void onAttach(ScopeInfo info) {
        info.listenFor(KeeperConversion.class, this::onConversion);
    }

    private void onConversion(KeeperConversion event) {
        event.cancel();
    }
}
