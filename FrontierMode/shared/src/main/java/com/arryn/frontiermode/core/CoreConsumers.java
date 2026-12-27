package com.arryn.frontiermode.core;

import com.arryn.frontiermode.core.server.ServerTasks;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.ingress.GlobalConsumers;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * {@code core}'s global consumers, written once for both lines:
 * <ul>
 * <li>the hitbox scale, which scales the new size of an entity a {@link ScaleSource} claims;</li>
 * <li>the death line, which lends a mob a module added its name while the death line of a player, or of a player's pet,
 * is built;</li>
 * <li>the arrow, which refreshes a scaled arrow's size once it is in the level.</li>
 * </ul>
 *
 * <p>Each line's {@code CoreIngress} translates the loader's events to {@link HitboxResize}, {@link PlayerDying},
 * {@link PetDying} and {@link ProjectileJoining} and installs these. The render scale is not here: it is a
 * {@code PoseStack} scale around the vanilla render, on each line's render events.
 */
// see wiki frontiermode/architecture/core § Registration, § Death lines, § Arrow scale
public final class CoreConsumers {

    // Vanilla's mob step height, in blocks.
    private static final float VANILLA_STEP_HEIGHT = 0.6F;

    private CoreConsumers() {
    }

    /** A fresh set of consumers: build one in the ingress's side-keyed factory. */
    public static GlobalConsumers declare() {
        GlobalConsumers declared = new GlobalConsumers();
        AtomicBoolean logged = new AtomicBoolean();
        declared.listenForAll(HitboxResize.class, event -> onResize(event, logged));
        declared.listenForAll(PlayerDying.class, event -> lendDeathNames(event.source(), event.player()));
        declared.listenForAll(PetDying.class, event -> lendDeathNames(event.source(), event.pet()));
        declared.listenForAll(ProjectileJoining.class, event -> event.arrow().refreshDimensions());
        return declared;
    }

    /**
     * Asks about the two mobs vanilla's death line can name: what caused the damage (for an arrow or a thrown potion,
     * the shooter or thrower) and the victim's kill credit, which a fall or a burn line names.
     */
    private static void lendDeathNames(DamageSource source, LivingEntity dying) {
        lendDeathName(source.getEntity());
        lendDeathName(dying.getKillCredit());
    }

    // A mob with a custom name keeps it, which also means a mob that is both of the two is asked about once. The name
    // goes back to none once the tick's work is done, after vanilla has built the line.
    private static void lendDeathName(Entity entity) {
        if (!(entity instanceof Mob mob) || mob.hasCustomName()) {
            return;
        }
        DeathNameRequest request = new DeathNameRequest(mob);
        Satchel.require().eventBus().post(request);
        request.answered().ifPresent(key -> {
            mob.setCustomName(Component.translatable(key, mob.getType().getDescription()));
            ServerTasks.nextTick(mob.level(), () -> mob.setCustomName(null));
            OUT.debug("[Core] lendDeathName(): " + EntityType.getKey(mob.getType()) + " named by " + key
                    + " for the death line");
        });
    }

    /**
     * Scales the new size with the eye height, and applies the step-up rule. The scale comes from
     * {@link EntityScales}, which each source answers from a lookup that server and client agree on.
     */
    private static void onResize(HitboxResize event, AtomicBoolean logged) {
        Entity entity = event.entity();
        float scale = EntityScales.scaleOf(entity);
        if (logged.compareAndSet(false, true)) {
            OUT.debug("[Core] onResize(): the hitbox-scale consumer fired for the first time, for "
                    + EntityType.getKey(entity.getType()) + " at scale " + scale);
        }
        if (scale != 1.0F) {
            event.resize(event.newSize().scale(scale));
        }
        if (scale > 1.0F) {
            // A mob that is bigger should clear what its size clears: vanilla's 0.6 step height is for a
            // 1-block-wide, 2-tall body. The step also drives pathfinding, so a big mob plans over taller
            // steps too. Never lowers one, so it is safe on every dimension refresh. It is not a jump: vanilla has no
            // jump-height attribute for mobs.
            FrontierLine.raiseStepHeight(entity, VANILLA_STEP_HEIGHT * scale);
        }
    }
}
