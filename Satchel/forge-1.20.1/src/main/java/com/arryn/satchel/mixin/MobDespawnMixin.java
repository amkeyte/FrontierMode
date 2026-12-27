package com.arryn.satchel.mixin;

import com.arryn.satchel.common.ingress.MobDespawnCheck;
import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Posts {@link MobDespawnCheck} at the head of vanilla's despawn check. Forge 1.20.1 has no event there: it
 * removes a hostile mob on Peaceful before it posts anything. The Wither overrides the check without calling
 * {@code Mob}'s, so it is a target of its own. {@code require} makes a target that did not take a load failure, not a
 * hook that silently does nothing.
 */
// see SAT_207
@Mixin({Mob.class, WitherBoss.class})
@PlatformBound(reason = "ingress")
public abstract class MobDespawnMixin {

    @Inject(method = "checkDespawn", at = @At("HEAD"), cancellable = true, require = 1)
    private void satchel$checkDespawn(CallbackInfo ci) {
        Mob mob = (Mob) (Object) this;
        if (!MobDespawnCheck.keeps(mob)) return;
        mob.setNoActionTime(0);
        ci.cancel();
    }
}
