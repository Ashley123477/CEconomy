package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.main.CEconomyRef;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class TradingPostBroadcastS2CPacket implements CustomPacketPayload {

    // 1. Define the packet type using ResourceLocation
    public static final Type<TradingPostBroadcastS2CPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "trading_post_broadcast_s2c"));

    // 2. Define the StreamCodec for serialization and deserialization
    public static final StreamCodec<FriendlyByteBuf, TradingPostBroadcastS2CPacket> STREAM_CODEC =
            StreamCodec.of(TradingPostBroadcastS2CPacket::encode, TradingPostBroadcastS2CPacket::new);

    private final String broadcastMessage;

    // 3. Constructor for sending the packet
    public TradingPostBroadcastS2CPacket(String broadcastMessage) {
        this.broadcastMessage = broadcastMessage;
    }

    // 4. Constructor for decoding the packet when received
    public TradingPostBroadcastS2CPacket(FriendlyByteBuf buf) {
        this.broadcastMessage = buf.readUtf(32767);  // Max UTF length
    }

    // 5. Serialize the data (write to buffer)
    public static void encode(FriendlyByteBuf buf, TradingPostBroadcastS2CPacket packet) {
        buf.writeUtf(packet.broadcastMessage);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    // 6. Handle the packet on the client side
    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (CEconomyMain.isDebugMode()) {
                System.out.println("[S2C DEBUG]: Handling received message: " + broadcastMessage);
            }

            ClientPacketHandlers.showBroadcast(context.player(), broadcastMessage);
            if (CEconomyMain.isDebugMode()) {
                System.out.println("[S2C DEBUG]: Message sent to player chat.");
            }
        });
    }

    // 7. Send the packet to all connected players
    public static void sendToAll(String message) {
        if (CEconomyMain.isDebugMode()) {
            System.out.println("[BroadcastS2C DEBUG]: Sending broadcast message: " + message);
        }
        PacketDistributor.sendToAllPlayers(new TradingPostBroadcastS2CPacket(message));
    }
}
