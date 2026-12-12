package igentuman.mbtool.integration.ftbquests.client;

import igentuman.mbtool.client.render.RotatingMultiblockRenderer;
import igentuman.mbtool.integration.ftbquests.MultiblockPreviewIcon;
import igentuman.mbtool.util.MultiblockStructure;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.joml.Matrix4f;

public final class MultiblockPreviewIconRenderer {
    private MultiblockPreviewIconRenderer() {}

    public static void draw(MultiblockPreviewIcon icon, GuiGraphics graphics, int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) return;
        MultiblockStructure structure = icon.structure();
        if (structure != null) {
            RotatingMultiblockRenderer.render(structure, graphics, x, y, w, h, icon.tag().rotationSpeed(), icon.tint());
            return;
        }
        Matrix4f transform = graphics.pose().last().pose();
        int textWidth = Math.max(1, (int) Math.ceil(w * Math.hypot(transform.m00(), transform.m01())));
        int textHeight = Math.max(1, (int) Math.ceil(h * Math.hypot(transform.m10(), transform.m11())));
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale((float) w / textWidth, (float) h / textHeight, 1);
        graphics.drawWordWrap(Minecraft.getInstance().font,
                Component.translatable("gui.mbtool.ftbquests.missing", icon.tag().structure()),
                4, 4, Math.max(1, textWidth - 8), 0xFFFF8080);
        graphics.pose().popPose();
    }
}
