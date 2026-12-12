package igentuman.mbtool.integration.ftbquests;

import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.icon.Icon;
import igentuman.mbtool.integration.ftbquests.client.MultiblockPreviewIconRenderer;
import igentuman.mbtool.util.MultiblockStructure;
import igentuman.mbtool.util.MultiblocksProvider;
import net.minecraft.client.gui.GuiGraphics;

public final class MultiblockPreviewIcon extends Icon {
    private final MultiblockPreviewTag tag;
    private final Color4I color;
    private int revision = -1;
    private MultiblockStructure structure;

    public MultiblockPreviewIcon(MultiblockPreviewTag tag) {
        this(tag, Color4I.WHITE);
    }

    private MultiblockPreviewIcon(MultiblockPreviewTag tag, Color4I color) {
        this.tag = tag;
        this.color = color;
    }

    public MultiblockPreviewTag tag() {
        return tag;
    }

    public int tint() {
        return color.rgba();
    }

    public MultiblockStructure structure() {
        int current = MultiblocksProvider.getRevision();
        if (revision != current) {
            revision = current;
            structure = findStructure(tag.structure());
        }
        return structure;
    }

    public static MultiblockStructure findStructure(String id) {
        for (MultiblockStructure structure : MultiblocksProvider.getStructures()) {
            if (structure.getId() != null && structure.getId().toString().equals(id)) return structure;
        }
        for (MultiblockStructure structure : MultiblocksProvider.getStructures()) {
            String name = structure.getName();
            if (name != null && (id.equals(name) || ("mbtool.structure." + id).equals(name))) return structure;
        }
        return null;
    }

    @Override
    public double aspectRatio() {
        return (double) tag.width() / tag.height();
    }

    @Override
    public Icon withColor(Color4I color) {
        structure();
        MultiblockPreviewIcon copy = new MultiblockPreviewIcon(tag, color);
        copy.revision = revision;
        copy.structure = structure;
        return copy;
    }

    @Override
    public void draw(GuiGraphics graphics, int x, int y, int w, int h) {
        MultiblockPreviewIconRenderer.draw(this, graphics, x, y, w, h);
    }

    @Override
    public String toString() {
        return tag.toString();
    }
}
