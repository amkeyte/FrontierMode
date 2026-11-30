package com.arryn.frontiermode.admin.client;

import com.arryn.frontiermode.admin.common.RingColorPalette;
import com.arryn.frontiermode.border.common.fixture.Border;
import com.arryn.satchel.common.platform.PlatformBound;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;

/**
 * The debug view's border rings: a flat band at each Border's radius, colored by its layer, at the height of its
 * center. Draws the cache {@link AdminView#rings()} reads, which is empty while the view is off. Called from
 * {@code Rendering}'s {@code RenderLevelStageEvent} subscriber, beside {@code AdminViewMarkers}.
 */
@PlatformBound(reason = "render")
public final class AdminViewRings {

    private static final int SEGMENTS = 128;

    /** Total radial thickness = 0.3m */
    private static final float RING_HALF_THICKNESS = 0.15f;

    private AdminViewRings() {
    }

    // ---------------------------------------------------------------------
    // Public entry point
    // ---------------------------------------------------------------------

    public static void render(PoseStack poseStack) {
        List<Border> borders = AdminView.rings();
        if (borders.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();

        var camera = mc.gameRenderer.getMainCamera();
        var camPos = camera.getPosition();
        var buffers = mc.renderBuffers().bufferSource();

        poseStack.pushPose();
        try {
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);

            for (Border border : borders) {
                renderOne(border, poseStack, buffers, camera);
            }

            // CRITICAL: flush buffered geometry so later passes (including particles) render correctly
            buffers.endBatch();
        } finally {
            // CRITICAL: restore pose stack for subsequent render stages
            poseStack.popPose();
        }
    }
    // ---------------------------------------------------------------------
    // Rendering
    // ---------------------------------------------------------------------

    private static void renderOne(
            Border border,
            PoseStack poseStack,
            MultiBufferSource buffers,
            Camera camera
    ) {
        PoseStack.Pose pose = poseStack.last();
        Matrix4f matrix = pose.pose();

        VertexConsumer vc =
                buffers.getBuffer(RenderType.debugFilledBox());

        float radius = border.radius();
        Vector3f color = RingColorPalette.get(border.layer());

        // The ring's height is the border's own center().getY(), not a fixed constant: a fixed Y
        // would land arbitrarily relative to real terrain, possibly underground or depth-occluded.
        double cx = border.center().getX();
        double cy = border.center().getY();
        double cz = border.center().getZ();

        drawRingBand(
                matrix,
                vc,
                (float) cx,
                (float) cy,
                (float) cz,
                radius - RING_HALF_THICKNESS,
                radius + RING_HALF_THICKNESS,
                color
        );
    }

    // ---------------------------------------------------------------------
    // Geometry
    // ---------------------------------------------------------------------

    private static void drawRingBand(
            Matrix4f matrix,
            VertexConsumer vc,
            float centerX,
            float centerY,
            float centerZ,
            float innerRadius,
            float outerRadius,
            Vector3f color
    ) {
        float step = (float) (Math.PI * 2.0 / SEGMENTS);

        for (int i = 0; i < SEGMENTS; i++) {
            float a1 = i * step;
            float a2 = (i + 1) * step;

            float cos1 = (float) Math.cos(a1);
            float sin1 = (float) Math.sin(a1);
            float cos2 = (float) Math.cos(a2);
            float sin2 = (float) Math.sin(a2);

            // Inner
            float ix1 = centerX + cos1 * innerRadius;
            float iz1 = centerZ + sin1 * innerRadius;
            float ix2 = centerX + cos2 * innerRadius;
            float iz2 = centerZ + sin2 * innerRadius;

            // Outer
            float ox1 = centerX + cos1 * outerRadius;
            float oz1 = centerZ + sin1 * outerRadius;
            float ox2 = centerX + cos2 * outerRadius;
            float oz2 = centerZ + sin2 * outerRadius;

            // Two triangles
            vertex(vc, matrix, ix1, centerY, iz1, color);
            vertex(vc, matrix, ox1, centerY, oz1, color);
            vertex(vc, matrix, ox2, centerY, oz2, color);

            vertex(vc, matrix, ix1, centerY, iz1, color);
            vertex(vc, matrix, ox2, centerY, oz2, color);
            vertex(vc, matrix, ix2, centerY, iz2, color);
        }
    }

    private static void vertex(
            VertexConsumer vc,
            Matrix4f matrix,
            float x,
            float y,
            float z,
            Vector3f color
    ) {
        // 1.21's vertex builder: addVertex and setColor, with no endVertex.
        vc.addVertex(matrix, x, y, z)
                .setColor(color.x(), color.y(), color.z(), 1.0f);
    }
}
