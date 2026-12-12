package igentuman.mbtool.network;

import igentuman.mbtool.Mbtool;
import igentuman.mbtool.client.BlockReplacementState;
import igentuman.mbtool.util.BlockEquivalencyManager;
import igentuman.mbtool.util.BlockReplacementPreferences;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

public record SyncBlockEquivalencyPacket(List<List<ResourceLocation>> groups) implements CustomPacketPayload {
    public static final Type<SyncBlockEquivalencyPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Mbtool.MODID, "sync_block_equivalency"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncBlockEquivalencyPacket> STREAM_CODEC =
            StreamCodec.of((buffer, packet) -> packet.write(buffer), SyncBlockEquivalencyPacket::read);

    public static SyncBlockEquivalencyPacket snapshot() {
        return new SyncBlockEquivalencyPacket(BlockEquivalencyManager.getGroups().stream()
                .map(group -> group.blocks().stream().map(BuiltInRegistries.BLOCK::getKey).toList()).toList());
    }

    private void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(groups.size());
        for (List<ResourceLocation> blocks : groups) {
            buffer.writeVarInt(blocks.size());
            for (ResourceLocation id : blocks) buffer.writeResourceLocation(id);
        }
    }

    private static SyncBlockEquivalencyPacket read(RegistryFriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        if (count < 0 || count > BlockReplacementPreferences.MAX_SETS) throw new IllegalArgumentException("Too many equivalency sets");
        List<List<ResourceLocation>> groups = new ArrayList<>();
        for (int set = 0; set < count; set++) {
            int size = buffer.readVarInt();
            if (size < 0 || size > BlockReplacementPreferences.MAX_MEMBERS) throw new IllegalArgumentException("Too many equivalent blocks");
            List<ResourceLocation> blocks = new ArrayList<>();
            for (int i = 0; i < size; i++) blocks.add(buffer.readResourceLocation());
            groups.add(List.copyOf(blocks));
        }
        return new SyncBlockEquivalencyPacket(List.copyOf(groups));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> BlockReplacementState.update(groups));
    }
}
