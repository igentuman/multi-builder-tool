package igentuman.mbtool.client.handler;

import com.mojang.blaze3d.systems.RenderSystem;
import igentuman.mbtool.client.DismantleHandler;
import igentuman.mbtool.client.render.DismantleOverlayRenderer;
import igentuman.mbtool.client.render.GuiStructureRenderer;
import igentuman.mbtool.client.render.MultiblockRenderer;
import igentuman.mbtool.client.render.PreviewRenderer;
import igentuman.mbtool.item.MultibuilderItem;
import igentuman.mbtool.util.PlacedStructure;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4fStack;

import static igentuman.mbtool.Mbtool.MODID;
import static igentuman.mbtool.Mbtool.MBTOOL;

@EventBusSubscriber(modid = MODID, value = Dist.CLIENT)
public class ClientEventHandler {

    @SubscribeEvent
    public static void onRenderFrame(RenderFrameEvent.Pre event) {
        MultiblockRenderer.beginFrame();
    }

    @SubscribeEvent
    public static void onRenderFrameEnd(RenderFrameEvent.Post event) {
        GuiStructureRenderer.closeEvictedThumbnails();
    }

    @SubscribeEvent
    public static void onRenderAfterLevel(RenderLevelStageEvent.AfterLevel event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null) return;

        boolean dismantling = DismantleHandler.isDismantling();
        PlacedStructure dismantled = dismantling ? DismantleHandler.getDismantlingStructure() : null;
        ItemStack mainItem = player.getItemInHand(InteractionHand.MAIN_HAND);
        if (dismantling ? dismantled == null
                : !mainItem.is(MBTOOL.get()) || !ClientHandler.hasStructure(mainItem)
                    || !ClientHandler.canShowPreview(player, mainItem)) {
            return;
        }

        Vec3 camera = mc.gameRenderer.mainCamera().position();
        SubmitNodeStorage submits = new SubmitNodeStorage();
        if (dismantling) {
            DismantleOverlayRenderer.submitOverlay(event.getPoseStack(), submits, dismantled, camera);
        } else {
            PreviewRenderer.submitPreview(event.getPoseStack(), submits, camera, mc.getDeltaTracker().getRealtimeDeltaTicks());
        }
        if (submits.getSubmitsPerOrder().isEmpty()) return;

        // Draw once the world targets have been composited, with their camera transform.
        Matrix4fStack modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix();
        try {
            modelView.mul(event.getModelViewMatrix());
            mc.gameRenderer.featureRenderDispatcher().renderAllFeatures(submits);
        } finally {
            modelView.popMatrix();
        }
    }

    @SubscribeEvent
    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        
        if (player == null) return;
        
        // Check if shift is pressed
        if (!mc.options.keyShift.isDown()) return;
        
        // Check if player is holding a MultibuilderItem
        ItemStack mainItem = player.getItemInHand(InteractionHand.MAIN_HAND);
        
        ItemStack multibuilderStack = null;
        if (!mainItem.isEmpty() && mainItem.is(MBTOOL.get())) {
            multibuilderStack = mainItem;
        }
        
        if (multibuilderStack == null) return;
        
        // Get the MultibuilderItem instance
        if (multibuilderStack.getItem() instanceof MultibuilderItem multibuilderItem) {
            double scrollDelta = event.getScrollDeltaY();
            
            if (scrollDelta > 0) {
                // Scroll up - rotate clockwise
                multibuilderItem.rotate(multibuilderStack, 1);
            } else if (scrollDelta < 0) {
                // Scroll down - rotate counter-clockwise
                multibuilderItem.rotate(multibuilderStack, -1);
            }
            
            // Cancel the event to prevent inventory scrolling
            event.setCanceled(true);
        }
    }
}