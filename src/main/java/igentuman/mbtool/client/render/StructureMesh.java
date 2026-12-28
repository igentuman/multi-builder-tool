package igentuman.mbtool.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;

/** Stores tessellated block geometry for replay into the GUI or world feature renderer. */
final class StructureMesh {
    private final Map<ChunkSectionLayer, LayerMesh> layers = new EnumMap<>(ChunkSectionLayer.class);

    static StructureMesh build(FakeStructureLevel level) {
        Minecraft mc = Minecraft.getInstance();
        var models = mc.getModelManager().getBlockStateModelSet();
        var renderer = new ModelBlockRenderer(mc.options.ambientOcclusion().get(), true, mc.getBlockColors());
        StructureMesh mesh = new StructureMesh();
        BlockQuadOutput output = (x, y, z, quad, instance) ->
            mesh.layers.computeIfAbsent(quad.materialInfo().layer(), layer -> new LayerMesh())
                .putBlockBakedQuad(x, y, z, quad, instance);

        for (Map.Entry<BlockPos, BlockState> entry : level.getBlocks().entrySet()) {
            BlockPos pos = entry.getKey();
            BlockState state = entry.getValue();
            if (state.getRenderShape() != RenderShape.MODEL) continue;
            try {
                renderer.tesselateBlock(output, pos.getX(), pos.getY(), pos.getZ(), level, pos,
                    state, models.get(state), state.getSeed(pos));
            } catch (RuntimeException ignored) {
                // A broken modded block model should not hide the rest of the preview.
            }
        }
        return mesh;
    }

    void submit(PoseStack poseStack, SubmitNodeCollector collector, Function<ChunkSectionLayer, RenderType> renderType,
                float opacity) {
        for (var entry : layers.entrySet()) {
            LayerMesh mesh = entry.getValue();
            collector.order(entry.getKey().ordinal()).submitCustomGeometry(poseStack, renderType.apply(entry.getKey()),
                (pose, buffer) -> mesh.emit(pose, buffer, opacity));
        }
    }

    private static final class LayerMesh implements VertexConsumer {
        private static final int FLOATS_PER_VERTEX = 5;
        private static final int INTS_PER_VERTEX = 4;
        private final FloatArrayList coordinates = new FloatArrayList();
        private final IntArrayList attributes = new IntArrayList();

        private void emit(PoseStack.Pose pose, VertexConsumer buffer, float opacity) {
            Vector3f position = new Vector3f();
            Vector3f normal = new Vector3f();
            for (int i = 0, j = 0; i < coordinates.size(); i += FLOATS_PER_VERTEX, j += INTS_PER_VERTEX) {
                pose.pose().transformPosition(coordinates.getFloat(i), coordinates.getFloat(i + 1),
                    coordinates.getFloat(i + 2), position);
                int packedNormal = attributes.getInt(j + 3);
                pose.transformNormal((byte) packedNormal / 127f, (byte) (packedNormal >> 8) / 127f,
                    (byte) (packedNormal >> 16) / 127f, normal);
                int color = attributes.getInt(j);
                int alpha = Math.round(ARGB.alpha(color) * opacity);
                buffer.addVertex(position.x, position.y, position.z, ARGB.color(alpha, color),
                    coordinates.getFloat(i + 3), coordinates.getFloat(i + 4), attributes.getInt(j + 1),
                    attributes.getInt(j + 2), normal.x, normal.y, normal.z);
            }
        }

        // putBlockBakedQuad uses the complete-vertex overload and applies NeoForge baked colors.
        @Override
        public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light,
                              float nx, float ny, float nz) {
            coordinates.add(x);
            coordinates.add(y);
            coordinates.add(z);
            coordinates.add(u);
            coordinates.add(v);
            attributes.add(color);
            attributes.add(overlay);
            attributes.add(light);
            attributes.add((Math.round(nx * 127f) & 255) | ((Math.round(ny * 127f) & 255) << 8)
                | ((Math.round(nz * 127f) & 255) << 16));
        }

        @Override public VertexConsumer addVertex(float x, float y, float z) { throw new UnsupportedOperationException(); }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { throw new UnsupportedOperationException(); }
        @Override public VertexConsumer setColor(int color) { throw new UnsupportedOperationException(); }
        @Override public VertexConsumer setUv(float u, float v) { throw new UnsupportedOperationException(); }
        @Override public VertexConsumer setUv1(int u, int v) { throw new UnsupportedOperationException(); }
        @Override public VertexConsumer setUv2(int u, int v) { throw new UnsupportedOperationException(); }
        @Override public VertexConsumer setNormal(float x, float y, float z) { throw new UnsupportedOperationException(); }
        @Override public VertexConsumer setLineWidth(float width) { throw new UnsupportedOperationException(); }
    }
}
