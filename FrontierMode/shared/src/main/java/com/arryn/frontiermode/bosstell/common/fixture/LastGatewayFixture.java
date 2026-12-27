package com.arryn.frontiermode.bosstell.common.fixture;

import com.arryn.satchel.common.fixture.SatchelFixture;
import com.arryn.satchel.common.util.Ids;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The last gateway each player was near on the End's outer islands, in {@code LastGatewayBundle} on
 * {@code TELL_JIG}. Saved with the End's level, so it outlasts a logout and a restart. {@code EndGateways} is what
 * looks for one and what answers for a player.
 */
// see wiki frontiermode/architecture/special-compass § Enchanted in the End
public final class LastGatewayFixture extends SatchelFixture {

    private static final String KEY_GATEWAYS = "gateways";

    private final Map<UUID, BlockPos> gateways = new HashMap<>();

    public LastGatewayFixture() {
        registerCustom(KEY_GATEWAYS, this::saveGateways, this::loadGateways);
    }

    /** The gateway remembered for {@code playerId}, or empty for a player who has been near none. */
    public Optional<BlockPos> of(UUID playerId) {
        return Optional.ofNullable(gateways.get(playerId));
    }

    /** Remembers {@code gateway} for {@code playerId} in place of the one before. The one already held writes nothing. */
    public void remember(UUID playerId, BlockPos gateway) {
        if (gateway.equals(gateways.put(playerId, gateway))) {
            return;
        }
        markDirty();
        OUT.debug("[BossTell] player " + Ids.shortId(playerId) + " remembers the End gateway at " + gateway);
    }

    private void saveGateways(CompoundTag root) {
        ListTag list = new ListTag();
        gateways.forEach((playerId, gateway) -> {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("playerId", playerId);
            tag.putInt("x", gateway.getX());
            tag.putInt("y", gateway.getY());
            tag.putInt("z", gateway.getZ());
            list.add(tag);
        });
        root.put(KEY_GATEWAYS, list);
    }

    private void loadGateways(CompoundTag root) {
        gateways.clear();
        for (Tag entry : root.getList(KEY_GATEWAYS, Tag.TAG_COMPOUND)) {
            CompoundTag tag = (CompoundTag) entry;
            gateways.put(tag.getUUID("playerId"), new BlockPos(tag.getInt("x"), tag.getInt("y"), tag.getInt("z")));
        }
    }
}
