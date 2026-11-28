package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.main.CEconomyRef;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.minecraft.server.level.ServerLevel;

public class TradingPostSetTradePriceS2CPacket implements CustomPacketPayload {

    // Define packet type using ResourceLocation
    public static final Type<TradingPostSetTradePriceS2CPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "tradingpost_set_trade_price_s2c"));

    // Define the StreamCodec for serialization and deserialization
    public static final StreamCodec<FriendlyByteBuf, TradingPostSetTradePriceS2CPacket> STREAM_CODEC =
            StreamCodec.of(TradingPostSetTradePriceS2CPacket::encode, TradingPostSetTradePriceS2CPacket::new);

    private final BlockPos pos;
    private final long tradePrice;

    // Constructor for sending the packet
    public TradingPostSetTradePriceS2CPacket(BlockPos pos, long tradePrice) {
        this.pos = pos;
        this.tradePrice = tradePrice;
    }

    // Constructor for decoding the packet when received
    public TradingPostSetTradePriceS2CPacket(FriendlyByteBuf buf) {
        this.pos = buf.readBlockPos();
        this.tradePrice = buf.readLong();
    }

    // Serialization
    public static void encode(FriendlyByteBuf buf, TradingPostSetTradePriceS2CPacket packet) {
        buf.writeBlockPos(packet.pos);
        buf.writeLong(packet.tradePrice);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    // Handle the packet on the client side
    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            Level level = context.player().level();

            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof TradingPostBlockEntity tradingPost) {
                tradingPost.setTradePrice(tradePrice);
                if (CEconomyMain.isDebugMode()) {
                    System.out.println("[S2C DEBUG]: Updated client-side trade price to: " + tradePrice);
                }
            }
        });
    }

    // Send the packet to players tracking the chunk
    public static void sendToTrackingPlayers(Level level, BlockPos pos, long tradePrice) {
        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            PacketDistributor.sendToPlayersTrackingChunk(
                    serverLevel,
                    serverLevel.getChunkAt(pos).getPos(),
                    new TradingPostSetTradePriceS2CPacket(pos, tradePrice)
            );
        }
    }
}
