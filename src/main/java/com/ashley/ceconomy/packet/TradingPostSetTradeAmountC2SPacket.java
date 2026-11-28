package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.ceconomy.main.CEconomyRef;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class TradingPostSetTradeAmountC2SPacket implements CustomPacketPayload {

    private static final int MAX_TRADE_AMOUNT = 1728;

    // Define the packet type using ResourceLocation
    public static final Type<TradingPostSetTradeAmountC2SPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "tradingpost_set_trade_amount_c2s"));

    // Define the StreamCodec for serialization and deserialization
    public static final StreamCodec<FriendlyByteBuf, TradingPostSetTradeAmountC2SPacket> STREAM_CODEC =
            StreamCodec.of(TradingPostSetTradeAmountC2SPacket::encode, TradingPostSetTradeAmountC2SPacket::new);

    private final BlockPos pos;
    private final int tradeAmount;

    // Constructor for sending the packet
    public TradingPostSetTradeAmountC2SPacket(BlockPos pos, int tradeAmount) {
        this.pos = pos;
        this.tradeAmount = tradeAmount;
    }

    // Constructor for decoding the packet when received
    public TradingPostSetTradeAmountC2SPacket(FriendlyByteBuf buf) {
        this.pos = buf.readBlockPos();
        this.tradeAmount = buf.readInt();
    }

    // Static method for serialization
    public static void encode(FriendlyByteBuf buf, TradingPostSetTradeAmountC2SPacket packet) {
        buf.writeBlockPos(packet.pos);
        buf.writeInt(packet.tradeAmount);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    // Handle the packet on the server side
    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (tradeAmount < 1 || tradeAmount > MAX_TRADE_AMOUNT) return;

            TradingPostBlockEntity tradingPost = ServerPacketValidation.getOpenTradingPostEditor(player, pos);
            if (tradingPost != null) {
                tradingPost.setTradeAmount(tradeAmount);
                tradingPost.sync();

                TradingPostSetTradeAmountS2CPacket.sendToTrackingPlayers(player.level(), pos, tradeAmount);
            }
        });
    }

    public static void send(BlockPos pos, int tradeAmount) {
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new TradingPostSetTradeAmountC2SPacket(pos, tradeAmount));
    }
}
