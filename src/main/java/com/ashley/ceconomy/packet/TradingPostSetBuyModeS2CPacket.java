package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.main.CEconomyRef;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class TradingPostSetBuyModeS2CPacket implements CustomPacketPayload {

    // Packet type definition
    public static final Type<TradingPostSetBuyModeS2CPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "tradingpost_set_buy_mode_s2c"));

    // StreamCodec for serialization/deserialization
    public static final StreamCodec<FriendlyByteBuf, TradingPostSetBuyModeS2CPacket> STREAM_CODEC =
            StreamCodec.of(TradingPostSetBuyModeS2CPacket::encode, TradingPostSetBuyModeS2CPacket::new);

    private final BlockPos pos;
    private final boolean buyMode;

    // Constructor for sending the packet
    public TradingPostSetBuyModeS2CPacket(BlockPos pos, boolean buyMode) {
        this.pos = pos;
        this.buyMode = buyMode;
    }

    // Constructor for decoding when received
    public TradingPostSetBuyModeS2CPacket(FriendlyByteBuf buf) {
        this.pos = buf.readBlockPos();
        this.buyMode = buf.readBoolean();
    }

    // Encoding data to buffer
    public static void encode(FriendlyByteBuf buf, TradingPostSetBuyModeS2CPacket packet) {
        buf.writeBlockPos(packet.pos);
        buf.writeBoolean(packet.buyMode);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    // Handle packet on client side
    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            ClientPacketHandlers.syncBuyMode(context.player(), pos, buyMode);
        });
    }
    public static void sendToClient(ServerPlayer player, BlockPos pos, boolean buyMode) {
        PacketDistributor.sendToPlayer(player, new TradingPostSetBuyModeS2CPacket(pos, buyMode));
    }

}
