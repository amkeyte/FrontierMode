package com.arryn.frontiermode.keeper;

import com.arryn.satchel.common.jig.guts.ScopeInfo;
import com.arryn.satchel.common.jig.mob.MobScope;
import com.arryn.satchel.common.trinket.Trinket;

/**
 * Lets a Keeper plan a path through the Galena it passes through, at a cost that makes it go around where it
 * can. A Keeper ability the Keeper kind subscribes on the server.
 */
// see wiki frontiermode/architecture/keeper/pad § Passing through
public final class GalenaPaths implements Trinket {

    // What crossing one such block adds to a path, against 1 for a step.
    private static final float COST = 8.0F;

    @Override
    public void onAttach(ScopeInfo info) {
        MobScope scope = info.scopeAs();
        KeeperLine.planThroughGalena(scope.mob(), COST);
    }
}
