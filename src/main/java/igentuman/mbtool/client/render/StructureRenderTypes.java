package igentuman.mbtool.client.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;

final class StructureRenderTypes {
    private static final RenderType SOLID = block("mbtool_preview_solid", RenderPipelines.SOLID_BLOCK, false);
    private static final RenderType CUTOUT = block("mbtool_preview_cutout", RenderPipelines.CUTOUT_BLOCK, false);
    private static final RenderType TRANSLUCENT = block("mbtool_preview_translucent", RenderPipelines.TRANSLUCENT_BLOCK, true);
    static final RenderType OUTLINE = RenderType.create("mbtool_preview_outline",
        RenderSetup.builder(RenderPipelines.LINES_TRANSLUCENT)
            .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
            .createRenderSetup());

    private StructureRenderTypes() {}

    private static RenderType block(String name, RenderPipeline pipeline, boolean translucent) {
        // Use the main target so PiP can redirect the attachments and the world preview can draw after compositing.
        var setup = RenderSetup.builder(pipeline).useLightmap().withTexture("Sampler0", TextureAtlas.LOCATION_BLOCKS);
        if (translucent) setup.sortOnUpload();
        return RenderType.create(name, setup.createRenderSetup());
    }

    static RenderType preview(ChunkSectionLayer layer) {
        return switch (layer) {
            case SOLID -> SOLID;
            case CUTOUT -> CUTOUT;
            case TRANSLUCENT -> TRANSLUCENT;
        };
    }

    static RenderType ghost(ChunkSectionLayer layer) {
        // All materials blend in the world preview, including normally opaque blocks.
        return TRANSLUCENT;
    }
}
