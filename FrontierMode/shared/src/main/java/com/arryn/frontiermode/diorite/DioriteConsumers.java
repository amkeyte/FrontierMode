package com.arryn.frontiermode.diorite;

import com.arryn.satchel.common.ingress.GlobalConsumers;

/**
 * The diorite module's global consumers, written once for both lines: the one consumer of {@link BlockStripped}. Each
 * line's {@code DioriteIngress} installs these.
 */
public final class DioriteConsumers {

    private DioriteConsumers() {
    }

    /** A fresh set of consumers: build one in the ingress's side-keyed factory. */
    public static GlobalConsumers declare() {
        GlobalConsumers declared = new GlobalConsumers();
        declared.listenForAll(BlockStripped.class, TreeSapDrops::onBlockStripped);
        return declared;
    }
}
