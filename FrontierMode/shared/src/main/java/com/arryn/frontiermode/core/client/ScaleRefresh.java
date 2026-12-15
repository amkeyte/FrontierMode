package com.arryn.frontiermode.core.client;

import com.arryn.frontiermode.core.EntityScales;
import com.arryn.satchel.common.jig.guts.ScopeInfo;
import com.arryn.satchel.common.jig.player.PlayerScope;
import com.arryn.satchel.common.trinket.Ticking;
import com.arryn.satchel.common.util.Ids;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * The client's hitbox follows the scale lookup, every tick (wiki/frontiermode/architecture/core.md § Scale refresh). An
 * entity's size can be known after the entity is: a mob joins a level before the first parcel of the synced fixture
 * lands, and {@code ClientFixtureCache} answers empty for 20 ticks after a miss. A refresh made once, at attach, reads
 * whatever the lookup held then, and a miss would leave the client's hitbox at 1.0 for the whole session. So this
 * Trinket on the client player host polls: for every entity in the local player's level that {@link EntityScales}
 * claims, it asks {@link EntityScales#scaleOf}, and when it holds no answer for the entity or a different one, it keeps
 * this one and calls {@code refreshDimensions()}. The first answer is applied too, which changes nothing when the
 * constructor read it right.
 *
 * <p>The answers are a weak map keyed by the entity, a field of the Trinket, so each ends with its entity and all with
 * the world. This is the client's only dimension refresh; the server refreshes where it writes a record or adopts a
 * mob.
 *
 * <p>A contribution names its class at mod init on every side, so it is contributed with a lambda: a dedicated server
 * never constructs one, and never loads the client types its body names.
 */
public final class ScaleRefresh implements Ticking {

    private final Map<Entity, Float> answers = new WeakHashMap<>();

    /** True when the Trinket holds no answer for an entity ({@code null}) or holds a different one. */
    public static boolean needsRefresh(Float known, float scale) {
        return known == null || known.floatValue() != scale;
    }

    @Override
    public void onTickAfter(ScopeInfo info) {
        Player player = Minecraft.getInstance().player;
        if (player == null || !info.scope().uuid().equals(new PlayerScope(player).uuid())) {
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        for (Entity entity : level.entitiesForRendering()) {
            if (!EntityScales.canBeScaled(entity)) {
                continue;
            }
            float scale = EntityScales.scaleOf(entity);
            if (!needsRefresh(answers.get(entity), scale)) {
                continue;
            }
            answers.put(entity, scale);
            float widthBefore = entity.getBbWidth();
            float heightBefore = entity.getBbHeight();
            entity.refreshDimensions();
            if (scale != 1.0F) {
                OUT.debug("[Core] ScaleRefresh: client side, " + Ids.shortId(entity.getUUID()) + " scale " + scale
                        + ", hitbox " + widthBefore + " x " + heightBefore + " -> " + entity.getBbWidth() + " x "
                        + entity.getBbHeight());
            }
        }
    }
}
