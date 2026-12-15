package com.arryn.frontiermode.core;

import com.arryn.frontiermode.core.client.ScaleRefresh;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.config.JigPolicies;
import com.arryn.satchel.common.trinket.Order;

/**
 * Entry point for {@code core} (wiki/frontiermode/architecture/core.md): where code lives that two or more modules use.
 * It has no jig, bundle or fixture, and its ingress is in each line folder. The module is a root with two
 * registrations, the arrow's {@link ScaleSource} and the client's {@link ScaleRefresh}, and is called first, before any
 * module that registers a {@link ScaleSource}.
 */
public final class CoreModule {

    private CoreModule() {
    }

    public static void init() {
        EntityScales.register(new ProjectileScaleSource());
        Satchel.contributePlayerTrinket("frontiermode:core", JigPolicies.SideApplicability.CLIENT, Order.NORMAL,
                ScaleRefresh.class, () -> new ScaleRefresh());
    }
}
