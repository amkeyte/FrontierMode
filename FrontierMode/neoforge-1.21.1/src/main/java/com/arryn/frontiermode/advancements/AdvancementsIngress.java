package com.arryn.frontiermode.advancements;

import com.arryn.frontiermode.FrontierKeys;
import com.arryn.satchel.common.ingress.IngressConfig;

/**
 * {@code neoforge-1.21.1}'s ingress for the advancements module (advancements.md § Registration): it installs
 * {@link AdvancementsConsumers} and translates no loader event. The mod entry registers {@link #build()} through a
 * lambda, server side, so this class loads when the server side boots.
 */
public final class AdvancementsIngress {

    private AdvancementsIngress() {
    }

    public static IngressConfig build() {
        IngressConfig ingress = new IngressConfig(FrontierKeys.ADVANCEMENTS_INGRESS);
        ingress.consumers(AdvancementsConsumers.declare());
        return ingress;
    }
}
