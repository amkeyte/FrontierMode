package com.arryn.frontiermode.border.common.fixture;

import java.util.Objects;
import java.util.UUID;

/**
 * A request to {@link BorderPlayerStatusFixture#accept} to recompute a player's status. It carries who the player is
 * and no derived Border data.
 */
public final class BorderPlayerStatusProposal {

    private final UUID playerId;

    public BorderPlayerStatusProposal(UUID playerId) {
        this.playerId = Objects.requireNonNull(playerId, "playerId");
    }

    UUID playerId() {
        return playerId;
    }
}
