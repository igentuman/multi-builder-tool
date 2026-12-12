package igentuman.mbtool.network;

import igentuman.mbtool.Mbtool;
import igentuman.mbtool.config.MbtoolConfig;
import igentuman.mbtool.container.MultibuilderContainer;
import igentuman.mbtool.container.MultibuilderSelectStructureContainer;
import igentuman.mbtool.integration.ae2.StructureCraftingManager;
import igentuman.mbtool.item.MultibuilderItem;
import igentuman.mbtool.util.BlockReplacementPreferences;
import igentuman.mbtool.util.MultiblockStructure;
import igentuman.mbtool.util.MultiblocksProvider;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

public record RequestStructureCraftPacket(int containerId, int slot, int structureIndex,
                                          BlockReplacementPreferences preferences) implements CustomPacketPayload {
    public static final Type<RequestStructureCraftPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Mbtool.MODID, "request_structure_craft"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RequestStructureCraftPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RequestStructureCraftPacket::containerId,
            ByteBufCodecs.VAR_INT, RequestStructureCraftPacket::slot,
            ByteBufCodecs.VAR_INT, RequestStructureCraftPacket::structureIndex,
            BlockReplacementPreferences.STREAM_CODEC, RequestStructureCraftPacket::preferences,
            RequestStructureCraftPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!MbtoolConfig.isAe2IntegrationEnabled()) return;
            if (!(context.player() instanceof ServerPlayer player) || player.containerMenu.containerId != containerId) return;
            int menuSlot = player.containerMenu instanceof MultibuilderContainer menu ? menu.getPlayerSlot()
                    : player.containerMenu instanceof MultibuilderSelectStructureContainer menu ? menu.getPlayerSlot() : -1;
            if (menuSlot < 0 || slot != menuSlot || slot >= player.getInventory().getContainerSize()) return;
            if (!player.containerMenu.stillValid(player)) return;
            List<MultiblockStructure> structures = MultiblocksProvider.getStructures();
            if (structureIndex < 0 || structureIndex >= structures.size()) return;
            ItemStack stack = player.getInventory().getItem(slot);
            if (!(stack.getItem() instanceof MultibuilderItem)) return;
            StructureCraftingManager.request(player, stack, structures.get(structureIndex), preferences);
        });
    }
}
