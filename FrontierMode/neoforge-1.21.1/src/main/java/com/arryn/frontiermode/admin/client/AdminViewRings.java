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
 * The debug view's border rings: at each Border's radius, colored by its layer, at the height of its center, a flat
 * band and an upright one crossing it, a "+" in section, so a ring shows from level with it as well as from above or
 * below. Draws the cache {@link AdminView#rings()} reads, which is empty while the view is off. Called from
 * {@code Rendering}'s {@code RenderLevelStageEvent} subscriber, beside {@code AdminViewMarkers}.
 */
@PlatformBound(reason = "render")
public final class AdminViewRings {

    private static final int SEGMENTS = 128;

    /** Half the width of each band: both are 0.3m wide. */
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

            // Draw what is buffered now, so that later passes (particles included) draw correctly.
            buffers.endBatch();
        } finally {
            // The render stages after this one get the pose stack back as it was.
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
                buffers.getBuffer(RenderType.debugSectionQuads());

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
                radius,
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
            float radius,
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

            // The flat band, from just inside the radius to just outside it.
            float inner = radius - RING_HALF_THICKNESS;
            float outer = radius + RING_HALF_THICKNESS;
            face(vc, matrix, color,
                    new Vector3f(centerX + cos1 * inner, centerY, centerZ + sin1 * inner),
                    new Vector3f(centerX + cos1 * outer, centerY, centerZ + sin1 * outer),
                    new Vector3f(centerX + cos2 * outer, centerY, centerZ + sin2 * outer),
                    new Vector3f(centerX + cos2 * inner, centerY, centerZ + sin2 * inner));

            // The upright band, on the radius.
            float x1 = centerX + cos1 * radius;
            float z1 = centerZ + sin1 * radius;
            float x2 = centerX + cos2 * radius;
            float z2 = centerZ + sin2 * radius;
            face(vc, matrix, color,
                    new Vector3f(x1, centerY - RING_HALF_THICKNESS, z1),
                    new Vector3f(x1, centerY + RING_HALF_THICKNESS, z1),
                    new Vector3f(x2, centerY + RING_HALF_THICKNESS, z2),
                    new Vector3f(x2, centerY - RING_HALF_THICKNESS, z2));
        }
    }

    // The render type draws a face from one side only, so each is given both ways round.
    private static void face(
            VertexConsumer vc,
            Matrix4f matrix,
            Vector3f color,
            Vector3f a,
            Vector3f b,
            Vector3f c,
            Vector3f d
    ) {
        vertex(vc, matrix, a, color);
        vertex(vc, matrix, b, color);
        vertex(vc, matrix, c, color);
        vertex(vc, matrix, d, color);

        vertex(vc, matrix, d, color);
        vertex(vc, matrix, c, color);
        vertex(vc, matrix, b, color);
        vertex(vc, matrix, a, color);
    }

    private static void vertex(
            VertexConsumer vc,
            Matrix4f matrix,
            Vector3f p,
            Vector3f color
    ) {
        // 1.21's vertex builder: addVertex and setColor, with no endVertex.
        vc.addVertex(matrix, p.x(), p.y(), p.z())
                .setColor(color.x(), color.y(), color.z(), 1.0f);
    }
}
