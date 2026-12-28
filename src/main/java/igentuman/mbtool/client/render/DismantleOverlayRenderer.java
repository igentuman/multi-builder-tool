package igentuman.mbtool.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import igentuman.mbtool.util.PlacedStructure;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public class DismantleOverlayRenderer {

    public static void submitOverlay(PoseStack poseStack, SubmitNodeCollector collector, PlacedStructure structure, Vec3 camera) {
        AABB box = structure.getBoundingBox();
        float alpha = Math.max(0.1f, 0.15f + 0.1f * (float) Math.sin(System.currentTimeMillis() * 0.005));
        poseStack.pushPose();
        try {
            poseStack.translate(box.minX - camera.x, box.minY - camera.y, box.minZ - camera.z);
            float maxX = (float) box.getXsize() + 1.0001f;
            float maxY = (float) box.getYsize() + 1.0001f;
            float maxZ = (float) box.getZsize() + 1.0001f;
            collector.submitCustomGeometry(poseStack, StructureRenderTypes.OUTLINE,
                (pose, buffer) -> addLineBox(buffer, pose.pose(), -0.0001f, -0.0001f, -0.0001f,
                    maxX, maxY, maxZ, 1f, 0f, 0f, alpha));
        } finally {
            poseStack.popPose();
        }
    }

    private static void addLineBox(VertexConsumer buffer, Matrix4f matrix,
                                    float minX, float minY, float minZ,
                                    float maxX, float maxY, float maxZ,
                                    float r, float g, float b, float a) {
        int color = ((int)(a * 255) << 24) | ((int)(r * 255) << 16) | ((int)(g * 255) << 8) | (int)(b * 255);
        // Bottom face edges
        addLine(buffer, matrix, minX, minY, minZ, maxX, minY, minZ, color);
        addLine(buffer, matrix, maxX, minY, minZ, maxX, minY, maxZ, color);
        addLine(buffer, matrix, maxX, minY, maxZ, minX, minY, maxZ, color);
        addLine(buffer, matrix, minX, minY, maxZ, minX, minY, minZ, color);
        // Top face edges
        addLine(buffer, matrix, minX, maxY, minZ, maxX, maxY, minZ, color);
        addLine(buffer, matrix, maxX, maxY, minZ, maxX, maxY, maxZ, color);
        addLine(buffer, matrix, maxX, maxY, maxZ, minX, maxY, maxZ, color);
        addLine(buffer, matrix, minX, maxY, maxZ, minX, maxY, minZ, color);
        // Vertical edges
        addLine(buffer, matrix, minX, minY, minZ, minX, maxY, minZ, color);
        addLine(buffer, matrix, maxX, minY, minZ, maxX, maxY, minZ, color);
        addLine(buffer, matrix, maxX, minY, maxZ, maxX, maxY, maxZ, color);
        addLine(buffer, matrix, minX, minY, maxZ, minX, maxY, maxZ, color);
    }

    private static void addLine(VertexConsumer buffer, Matrix4f matrix,
                                 float x1, float y1, float z1,
                                 float x2, float y2, float z2, int color) {
        float dx = x2 - x1, dy = y2 - y1, dz = z2 - z1;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len == 0) return;
        float nx = dx / len, ny = dy / len, nz = dz / len;
        buffer.addVertex(matrix, x1, y1, z1).setColor(color).setNormal(nx, ny, nz).setLineWidth(2.0f);
        buffer.addVertex(matrix, x2, y2, z2).setColor(color).setNormal(nx, ny, nz).setLineWidth(2.0f);
    }
}
