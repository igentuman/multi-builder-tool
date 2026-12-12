package igentuman.mbtool.integration.ftbquests.client;

import dev.ftb.mods.ftblibrary.util.client.ImageComponent;
import igentuman.mbtool.integration.ftbquests.MultiblockPreviewIcon;
import igentuman.mbtool.integration.ftbquests.MultiblockPreviewTag;
import igentuman.mbtool.util.MultiblockStructure;

public final class MultiblockPreviewComponent extends ImageComponent {
    public String structureId;
    public double rotationSpeed;

    public MultiblockPreviewComponent(MultiblockPreviewTag tag) {
        structureId = tag.structure();
        rotationSpeed = tag.rotationSpeed();
        setWidth(tag.width());
        setHeight(tag.height());
        ImageAlign align = ImageAlign.byName(tag.align());
        setAlign(align == null ? ImageAlign.CENTER : align);
        setFit(tag.fit());
        setImage(new MultiblockPreviewIcon(tag));
    }

    public static MultiblockStructure findStructure(String id) {
        return MultiblockPreviewIcon.findStructure(id);
    }

    public MultiblockPreviewTag toTag() {
        return new MultiblockPreviewTag(structureId, getWidth(), getHeight(), getAlign().getName(), isFit(), rotationSpeed);
    }

    @Override
    public String toString() {
        return toTag().toString();
    }
}
