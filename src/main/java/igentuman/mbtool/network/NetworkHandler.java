package igentuman.mbtool.network;

import igentuman.mbtool.Mbtool;
import igentuman.mbtool.util.ModUtil;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid = Mbtool.MODID, bus = EventBusSubscriber.Bus.MOD)
public class NetworkHandler {
    
    @SubscribeEvent
    public static void register(final RegisterPayloadHandlersEvent event) {
        final PayloadRegistrar registrar = event.registrar(Mbtool.MODID).versioned("3");
        
        registrar.playToClient(
            SyncBlockEquivalencyPacket.TYPE,
            SyncBlockEquivalencyPacket.STREAM_CODEC,
            SyncBlockEquivalencyPacket::handle
        );

        registrar.playToServer(
            ToggleIgnoreCollisionsPacket.TYPE,
            ToggleIgnoreCollisionsPacket.STREAM_CODEC,
            ToggleIgnoreCollisionsPacket::handle
        );

        registrar.playToServer(
            SyncMultibuilderParamsPacket.TYPE,
            SyncMultibuilderParamsPacket.STREAM_CODEC,
            SyncMultibuilderParamsPacket::handle
        );
            
        registrar.playToClient(
            SyncStructuresPacket.TYPE,
            SyncStructuresPacket.STREAM_CODEC,
            SyncStructuresPacket::handle
        );
            
        registrar.playToClient(
            SyncSingleStructurePacket.TYPE,
            SyncSingleStructurePacket.STREAM_CODEC,
            SyncSingleStructurePacket::handle
        );
            
        registrar.playToServer(
            SyncRuntimeStructurePacket.TYPE,
            SyncRuntimeStructurePacket.STREAM_CODEC,
            SyncRuntimeStructurePacket::handle
        );
            
        registrar.playToServer(
            SelectStructurePacket.TYPE,
            SelectStructurePacket.STREAM_CODEC,
            SelectStructurePacket::handle
        );

        registrar.playToServer(
            DismantleStructurePacket.TYPE,
            DismantleStructurePacket.STREAM_CODEC,
            DismantleStructurePacket::handle
        );

        final PayloadRegistrar optional = registrar.optional();

        if(ModUtil.isAe2Loaded()) {
            optional.playToClient(
                SyncCraftingJobsPacket.TYPE,
                SyncCraftingJobsPacket.STREAM_CODEC,
                SyncCraftingJobsPacket::handle
            );

            optional.playToServer(
                CancelCraftingJobsPacket.TYPE,
                CancelCraftingJobsPacket.STREAM_CODEC,
                CancelCraftingJobsPacket::handle
            );

            optional.playToServer(
                RequestStructureCraftPacket.TYPE,
                RequestStructureCraftPacket.STREAM_CODEC,
                RequestStructureCraftPacket::handle
            );

            optional.playToServer(
                ToggleMeAccessPacket.TYPE,
                ToggleMeAccessPacket.STREAM_CODEC,
                ToggleMeAccessPacket::handle
            );

            optional.playToServer(
                ToggleMeAutocraftPacket.TYPE,
                ToggleMeAutocraftPacket.STREAM_CODEC,
                ToggleMeAutocraftPacket::handle
            );

            optional.playToServer(
                PacketAE2PatternTransfer.TYPE,
                PacketAE2PatternTransfer.STREAM_CODEC,
                PacketAE2PatternTransfer::handle
            );
        }
        if(ModUtil.isJEILoaded()) {
            optional.playToServer(
                    PacketJeiRecipeTransfer.TYPE,
                    PacketJeiRecipeTransfer.STREAM_CODEC,
                    PacketJeiRecipeTransfer::handle
            );
        }
    }
}