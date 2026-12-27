package com.arryn.frontiermode.bosstell;

import com.arryn.frontiermode.bosstell.common.CompassAttunement;
import com.arryn.frontiermode.bosstell.common.fixture.BossTellFixture;
import com.arryn.frontiermode.keeper.KeeperCreated;
import com.arryn.satchel.common.ingress.GlobalConsumers;
import com.arryn.satchel.common.util.out.OUT;

import java.util.Optional;
import java.util.UUID;

/**
 * The Tell module's global consumers, written once for both lines: the consumer of {@link CompassPickup}, and the
 * consumer of the Keeper's {@link KeeperCreated}. Each line's {@code BossTellIngress} installs these.
 */
public final class BossTellConsumers {

    private BossTellConsumers() {
    }

    /** A fresh set of consumers: build one in the ingress's side-keyed factory. */
    public static GlobalConsumers declare() {
        GlobalConsumers declared = new GlobalConsumers();
        declared.listenForAll(CompassPickup.class, BossTellConsumers::onPickup);
        declared.listenForAll(KeeperCreated.class, BossTellConsumers::onKeeperCreated);
        return declared;
    }

    /**
     * A Keeper was created for a Border: the Border gets its {@code "tell"} curve if it has none. Idempotent, so a
     * restart or a second creation is a no-op.
     */
    // see wiki frontiermode/architecture/keeper/code-map § Keeper events
    private static void onKeeperCreated(KeeperCreated created) {
        OUT.debug("[BossTell] KeeperCreated reached its consumer");
        BossTellFixture.createTellCurveIfAbsent(created.level(), created.borderId());
    }

    /**
     * An Admin Compass can be picked up by its owner alone. For anyone else the pickup is blocked and the compass stays
     * where it lies, so that the owner can still collect it, from their own death drop too. A compass with no recorded
     * owner is anyone's.
     */
    private static void onPickup(CompassPickup pickup) {
        OUT.debug("[BossTell] CompassPickup reached its consumer for " + pickup.picker().getGameProfile().getName());

        Optional<UUID> ownerId = CompassAttunement.ownerId(pickup.stack());
        if (ownerId.isEmpty()) {
            return;
        }
        if (!ownerId.get().equals(pickup.picker().getUUID())) {
            pickup.blockPickup();
        }
    }
}
