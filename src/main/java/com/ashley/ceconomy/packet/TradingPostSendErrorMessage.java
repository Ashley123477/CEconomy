package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.main.CEconomyRef;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class TradingPostSendErrorMessage implements CustomPacketPayload {

    // 1. Define the packet type
    public static final Type<TradingPostSendErrorMessage> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "trading_post_send_error_message"));

    // 2. Define the StreamCodec for serialization and deserialization
    public static final StreamCodec<FriendlyByteBuf, TradingPostSendErrorMessage> STREAM_CODEC =
            StreamCodec.of(TradingPostSendErrorMessage::encode, TradingPostSendErrorMessage::new);

    private final String message;

    // Constructor for sending the packet
    public TradingPostSendErrorMessage(String message) {
        this.message = message;
    }

    // Constructor for decoding the packet when received
    public TradingPostSendErrorMessage(FriendlyByteBuf buf) {
        this.message = buf.readUtf(100);  // Read the message from the buffer
    }

    // 3. Encode the packet data to be sent over the network
    public static void encode(FriendlyByteBuf buf, TradingPostSendErrorMessage packet) {
        buf.writeUtf(packet.message, 100);  // Write the message to the buffer
    }

    // 4. Return the packet type for registration
    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    // 5. Handle the received packet on the client side
    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            ClientPacketHandlers.showTradeError(message);
        });
    }

    // 6. Helper method to send the error message to the client
    public static void sendToClient(ServerPlayer player, String message) {
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new TradingPostSendErrorMessage(message));
    }
}
