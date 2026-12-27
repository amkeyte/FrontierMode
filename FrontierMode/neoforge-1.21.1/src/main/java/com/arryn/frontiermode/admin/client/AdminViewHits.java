package com.arryn.frontiermode.admin.client;

import com.arryn.frontiermode.admin.common.DebugViewTick;
import com.arryn.satchel.common.platform.PlatformBound;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.Locale;
import java.util.Map;

/**
 * The debug view's hit number: the damage of the player's own hit, to one decimal, in white just above the mob's head
 * for 2 seconds. Drawn through walls at full opacity, facing the camera, at vanilla's name-tag scale and fixed in the
 * world, so it shrinks with distance. Called from {@code Rendering}'s {@code RenderLevelStageEvent} subscriber beside
 * the markers.
 *
 * <p>The same class on both lines but for the x scale: 1.21.1's camera rotation is turned half a turn from 1.20.1's, so
 * x is scaled by {@code +SCALE} here, as vanilla's name tag does on this line; the text is culled from behind.
 */
// see wiki frontiermode/architecture/admin-tools § Debug view
@PlatformBound(reason = "render")
public final class AdminViewHits {

    // Vanilla's name-tag scale.
    private static final float SCALE = 0.025F;

    // A small gap above the top of the head, which is under where a name tag sits.
    private static final double GAP = 0.2;

    // Full block and sky light, so the number does not darken in a cave.
    private static final int FULL_LIGHT = 0xF000F0;

    private AdminViewHits() {
    }

    public static void render(PoseStack pose, Camera camera, float partialTick) {
        Map<LivingEntity, DebugViewTick.Hit> hits = AdminView.hits();
        if (hits.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        Vec3 cam = camera.getPosition();

        hits.forEach((entity, hit) -> {
            if (entity.isRemoved()) {
                return;
            }
            double x = Mth.lerp(partialTick, entity.xOld, entity.getX());
            double y = Mth.lerp(partialTick, entity.yOld, entity.getY()) + entity.getBbHeight() + GAP;
            double z = Mth.lerp(partialTick, entity.zOld, entity.getZ());
            pose.pushPose();
            pose.translate(x - cam.x, y - cam.y, z - cam.z);
            pose.mulPose(camera.rotation());
            pose.scale(SCALE, -SCALE, SCALE);
            Matrix4f matrix = pose.last().pose();
            String text = String.format(Locale.ROOT, "%.1f", hit.amount());
            // The see-through mode with an opaque color: vanilla's own see-through pass uses a faint one.
            font.drawInBatch(text, -font.width(text) / 2.0F, 0, 0xFFFFFFFF, false, matrix, buffers,
                    Font.DisplayMode.SEE_THROUGH, 0, FULL_LIGHT);
            pose.popPose();
        });
        buffers.endBatch();
    }
}
