package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.main.CEconomyRef;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.minecraft.server.level.ServerPlayer;

public class EnderBankSyncPacket implements CustomPacketPayload {

    // 1. Define the packet type using ResourceLocation
    public static final Type<EnderBankSyncPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "ender_bank_sync"));

    // 2. Define the StreamCodec for serialization and deserialization
    public static final StreamCodec<FriendlyByteBuf, EnderBankSyncPacket> STREAM_CODEC =
            StreamCodec.of(EnderBankSyncPacket::encode, EnderBankSyncPacket::new);

    private final long bankCurrency;

    // 3. Constructor for sending the packet
    public EnderBankSyncPacket(long bankCurrency) {
        this.bankCurrency = bankCurrency;
    }

    // 4. Constructor for decoding the packet when received
    public EnderBankSyncPacket(FriendlyByteBuf buf) {
        this.bankCurrency = buf.readLong();
    }

    // 5. Serialize the data (write to buffer)
    public static void encode(FriendlyByteBuf buf, EnderBankSyncPacket packet) {
        buf.writeLong(packet.bankCurrency);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    // 6. Handle the packet on the client side
    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            ClientPacketHandlers.syncEnderBank(context.player(), bankCurrency);
        });
    }

    // 7. Helper method to send the packet to the client
    public static void sendToClient(ServerPlayer player, long currency) {
        PacketDistributor.sendToPlayer(player, new EnderBankSyncPacket(currency));
    }
}
