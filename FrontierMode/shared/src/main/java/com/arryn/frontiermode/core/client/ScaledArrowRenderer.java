package com.arryn.frontiermode.core.client;

import com.arryn.frontiermode.core.EntityScales;
import com.arryn.satchel.common.platform.PlatformBound;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.TippableArrowRenderer;
import net.minecraft.world.entity.projectile.Arrow;

/**
 * Draws an arrow at the size of the mob that shot it: vanilla's {@link TippableArrowRenderer} inside a
 * {@code PoseStack} scaled by {@link EntityScales#scaleOf}, the same scale its hitbox takes. An arrow whose owner is no
 * scaled mob reads 1.0 and is drawn as vanilla draws it. It names only vanilla calls that are the same on both lines,
 * so it is shared; {@code CoreClientEvents}, in each line folder, registers it for {@code EntityType.ARROW}, which
 * replaces vanilla's renderer for arrows.
 */
// see wiki frontiermode/architecture/core § Arrow scale
@PlatformBound(reason = "render")
public final class ScaledArrowRenderer extends TippableArrowRenderer {

    public ScaledArrowRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(Arrow arrow, float yaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer,
                       int packedLight) {
        float scale = EntityScales.scaleOf(arrow);
        poseStack.pushPose();
        poseStack.scale(scale, scale, scale);
        super.render(arrow, yaw, partialTicks, poseStack, buffer, packedLight);
        poseStack.popPose();
    }
}
