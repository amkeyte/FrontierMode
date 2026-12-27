package com.arryn.frontiermode.keeper.client;

import com.arryn.frontiermode.boss.BossMarkers;
import com.arryn.frontiermode.keeper.KeeperKind;
import com.arryn.frontiermode.keeper.common.EyeBrightness;
import com.arryn.satchel.common.platform.PlatformBound;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.LivingEntity;

/**
 * Draws shining amethyst eyes on a Keeper, the way vanilla draws an Enderman's, a Spider's and a Phantom's:
 * {@code RenderType.eyes}, which ignores the light around the mob, so they show at night as they do by day. There
 * is one layer for each mob type a Keeper can be, each with that model's own eye texture; see
 * {@link BossClientEvents}.
 *
 * <p>It draws only on an entity that the client's own roster holds as a live boss of the Keeper kind
 * ({@link BossMarkers}). A plain mob of the same type, and a boss of another kind, are left alone.
 *
 * <p>The eyes show how hurt the Keeper is: the brightness scales with the body's health over its maximum, both of
 * which the client already holds, down to a floor so a hurt Keeper stays findable. The brightness is
 * {@link EyeBrightness}'s; how it becomes the draw call's color is this line's.
 */
// see wiki frontiermode/architecture/boss/presentation § Client-side visual marker,
//     wiki frontiermode/architecture/keeper/code-map § Client-side eyes and flash
@PlatformBound(reason = "render")
public final class BossEyesLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {

    private final RenderType renderType;

    public BossEyesLayer(RenderLayerParent<T, M> parent, ResourceLocation texture) {
        super(parent);
        this.renderType = RenderType.eyes(texture);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffer, int packedLight, T entity,
            float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
            float netHeadYaw, float headPitch) {
        if (!BossMarkers.kindOf(entity).filter(KeeperKind.KEY::equals).isPresent()) {
            return;
        }
        VertexConsumer vc = buffer.getBuffer(renderType);
        float brightness = EyeBrightness.of(entity.getHealth(), entity.getMaxHealth());
        // 1.21's draw call takes one packed color, not four floats.
        getParentModel().renderToBuffer(pose, vc, 15728640, OverlayTexture.NO_OVERLAY,
                FastColor.ARGB32.colorFromFloat(1.0F, brightness, brightness, brightness));
    }
}
