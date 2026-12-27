package com.arryn.frontiermode.diorite.entities;

import com.arryn.frontiermode.FrontierRegisters;
import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.diorite.DioriteRegisters;
import com.arryn.frontiermode.diorite.common.DioriteRules;
import com.arryn.frontiermode.effects.server.EffectsAPI;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

/**
 * The thrown Edge Stone. It poofs the instant it crosses the Frontier line, in flight and in either direction. The test
 * runs on the server only: the first tick records whether the stone is outside the Frontier, and a later change of that
 * is the crossing. It is not saved. A stone that hits something first just breaks, as a snowball does, with no damage
 * and no drop.
 */
// see wiki frontiermode/architecture/diorite-tools § The Edge Stone
public final class EdgeStone extends ThrowableItemProjectile {

    /** Vanilla snowball's entity event for "show break particles". */
    private static final byte BREAK_EVENT = 3;

    /** Whether the first server tick was outside the Frontier; null until that tick. */
    private Boolean startedOutside;

    public EdgeStone(EntityType<? extends EdgeStone> type, Level level) {
        super(type, level);
    }

    public EdgeStone(Level level, LivingEntity thrower) {
        super(DioriteRegisters.EDGE_STONE_ENTITY.get(), thrower, level);
    }

    @Override
    protected Item getDefaultItem() {
        return DioriteRegisters.EDGE_STONE.get();
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || isRemoved()) {
            return;
        }
        boolean outside = BorderAPI.frontierDistanceAt(level(), blockPosition()) > 0;
        if (startedOutside == null) {
            startedOutside = outside;
        } else if (outside != startedOutside) {
            poof(level());
        }
    }

    private void poof(Level level) {
        EffectsAPI.broadcastParticle(level, ParticleTypes.POOF, getX(), getY(), getZ(),
                DioriteRules.edgeStonePoofParticles(), 0.2, 0.2, 0.2, 0.02);
        EffectsAPI.broadcastSound(level, getX(), getY(), getZ(),
                FrontierRegisters.EDGE_STONE.get(), SoundSource.NEUTRAL, 1.0F * DioriteRules.edgeStoneGain(), 1.0F);
        discard();
    }

    /** Hits a block or an entity: breaks with vanilla's item-break particles, no damage, no drop. */
    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!level().isClientSide) {
            level().broadcastEntityEvent(this, BREAK_EVENT);
            discard();
        }
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event == BREAK_EVENT) {
            ParticleOptions particle = new ItemParticleOption(ParticleTypes.ITEM, getItem());
            for (int i = 0; i < 8; i++) {
                level().addParticle(particle, getX(), getY(), getZ(), 0.0, 0.0, 0.0);
            }
        } else {
            super.handleEntityEvent(event);
        }
    }
}
