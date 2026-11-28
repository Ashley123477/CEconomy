package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.ceconomy.main.CEconomyRef;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class TradingPostBroadcastC2SPacket implements CustomPacketPayload {

    // 1. Define the packet type using ResourceLocation
    public static final Type<TradingPostBroadcastC2SPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "trading_post_broadcast_c2s"));

    // 2. Define the StreamCodec for serialization and deserialization
    public static final StreamCodec<FriendlyByteBuf, TradingPostBroadcastC2SPacket> STREAM_CODEC =
            StreamCodec.of(TradingPostBroadcastC2SPacket::encode, TradingPostBroadcastC2SPacket::new);

    private final BlockPos pos;

    // 3. Constructor for sending the packet
    public TradingPostBroadcastC2SPacket(BlockPos pos) {
        this.pos = pos;
    }

    // 4. Constructor for decoding the packet when received
    public TradingPostBroadcastC2SPacket(FriendlyByteBuf buf) {
        this.pos = buf.readBlockPos();
    }

    // 5. Serialize the data (write to buffer)
    public static void encode(FriendlyByteBuf buf, TradingPostBroadcastC2SPacket packet) {
        buf.writeBlockPos(packet.pos);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    // 6. Handle the packet on the server side
    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            TradingPostBlockEntity tradingPost = ServerPacketValidation.getOpenTradingPostEditor(player, pos);
            if (tradingPost != null && tradingPost.isTradeValid()) {
                tradingPost.triggerBroadcast();  // Trigger server-side broadcast logic
            }
        });
    }

    // 7. Send the packet to the server
    public static void sendToServer(BlockPos pos) {
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new TradingPostBroadcastC2SPacket(pos));
    }
}
