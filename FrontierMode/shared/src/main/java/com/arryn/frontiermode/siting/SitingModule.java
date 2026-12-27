package com.arryn.frontiermode.siting;

import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.config.JigPolicies;
import com.arryn.satchel.common.util.out.OUT;

/**
 * The siting module: finding a spot that is good for a thing. It holds the shared check of the ground, the candidate
 * generators, and the search for a new world's starting site. It depends on Border, and Keeper and structure depend on
 * it.
 *
 * <p>It keeps no jig: the one game event it hears, a new world's spawn choice, reaches it through the module's ingress
 * and {@link SitingConsumers}.
 */
// see wiki frontiermode/architecture/siting
public final class SitingModule {

    private SitingModule() {
    }

    public static void init() {
        OUT.info("[Siting] init(): Module initiating.");
    }
}
