package igentuman.mbtool.mixin.ftbquests;

import dev.architectury.networking.NetworkManager;
import dev.ftb.mods.ftblibrary.icon.ItemIcon;
import dev.ftb.mods.ftblibrary.ui.ContextMenuItem;
import dev.ftb.mods.ftbquests.client.gui.quests.QuestPanel;
import dev.ftb.mods.ftbquests.client.gui.quests.QuestScreen;
import dev.ftb.mods.ftbquests.net.CreateObjectMessage;
import dev.ftb.mods.ftbquests.quest.Chapter;
import dev.ftb.mods.ftbquests.quest.ChapterImage;
import igentuman.mbtool.Mbtool;
import igentuman.mbtool.integration.ftbquests.MultiblockPreviewIcon;
import igentuman.mbtool.integration.ftbquests.MultiblockPreviewTag;
import igentuman.mbtool.integration.ftbquests.client.MultiblockPreviewEditor;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.List;

@Mixin(value = QuestPanel.class, remap = false)
public abstract class ChapterPreviewMenuMixin {
    @Shadow @Final private QuestScreen questScreen;
    @Shadow protected double questX;
    @Shadow protected double questY;

    @ModifyArg(method = "mousePressed", at = @At(value = "INVOKE",
            target = "Ldev/ftb/mods/ftbquests/client/gui/quests/QuestScreen;openContextMenu(Ljava/util/List;)Ldev/ftb/mods/ftblibrary/ui/ContextMenu;"),
            index = 0, require = 0)
    private List<ContextMenuItem> mbtool$addPreview(List<ContextMenuItem> menu) {
        Chapter chapter = questScreen.getSelectedChapter().orElse(null);
        if (chapter == null) return menu;
        QuestScreen screen = questScreen;
        double x = questX, y = questY;
        double gridSize = Math.max(1, screen.getQuestButtonSize());
        menu.add(new ContextMenuItem(Component.translatable("gui.mbtool.ftbquests"),
                ItemIcon.getItemIcon(Mbtool.MBTOOL.get()), button ->
                MultiblockPreviewEditor.openCanvas(MultiblockPreviewEditor.defaultPreview(), screen::openGui, marker -> {
                    MultiblockPreviewTag tag = MultiblockPreviewTag.parse(marker).orElse(null);
                    if (tag == null) return;
                    ChapterImage image = new ChapterImage(0L, chapter);
                    CompoundTag data = new CompoundTag();
                    image.writeData(data, chapter.holderLookup());
                    data.putDouble("width", tag.width() / gridSize);
                    data.putDouble("height", tag.height() / gridSize);
                    image.readData(data, chapter.holderLookup());
                    image.setImage(new MultiblockPreviewIcon(tag)).setPosition(x, y);
                    NetworkManager.sendToServer(CreateObjectMessage.requestCreation(image));
                })));
        return menu;
    }
}
