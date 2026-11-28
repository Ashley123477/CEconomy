package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.registry.PacketRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import com.ashley.ceconomy.main.CEconomyRef;

public class TradingPostSetTradeAmountS2CPacket implements CustomPacketPayload {

    // Define packet type using ResourceLocation
    public static final Type<TradingPostSetTradeAmountS2CPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "tradingpost_set_trade_amount_s2c"));

    // Define the StreamCodec for serialization and deserialization
    public static final StreamCodec<FriendlyByteBuf, TradingPostSetTradeAmountS2CPacket> STREAM_CODEC =
            StreamCodec.of(TradingPostSetTradeAmountS2CPacket::encode, TradingPostSetTradeAmountS2CPacket::new);

    private final BlockPos pos;
    private final int tradeAmount;

    // Constructor for sending the packet
    public TradingPostSetTradeAmountS2CPacket(BlockPos pos, int tradeAmount) {
        this.pos = pos;
        this.tradeAmount = tradeAmount;
    }

    // Constructor for decoding the packet when received
    public TradingPostSetTradeAmountS2CPacket(FriendlyByteBuf buf) {
        this.pos = buf.readBlockPos();
        this.tradeAmount = buf.readInt();
    }

    // Serialization
    public static void encode(FriendlyByteBuf buf, TradingPostSetTradeAmountS2CPacket packet) {
        buf.writeBlockPos(packet.pos);
        buf.writeInt(packet.tradeAmount);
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
                tradingPost.setTradeAmount(tradeAmount);
                if (CEconomyMain.isDebugMode()) {
                    System.out.println("[S2C DEBUG]: Updated client-side trade amount to: " + tradeAmount);
                }
            }
        });
    }
    public static void sendToTrackingPlayers(Level level, BlockPos pos, int tradeAmount) {
        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            PacketDistributor.sendToPlayersTrackingChunk(
                    serverLevel,                                      // Cast Level to ServerLevel
                    serverLevel.getChunkAt(pos).getPos(),             // Get the chunk position
                    new TradingPostSetTradeAmountS2CPacket(pos, tradeAmount) // The packet being sent
            );
        }
    }
}
