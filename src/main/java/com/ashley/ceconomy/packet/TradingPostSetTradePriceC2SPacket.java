package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.ceconomy.config.CEconomyConfig;
import com.ashley.ceconomy.main.CEconomyRef;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class TradingPostSetTradePriceC2SPacket implements CustomPacketPayload {

    // Define the packet type using ResourceLocation
    public static final Type<TradingPostSetTradePriceC2SPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "tradingpost_set_trade_price_c2s"));

    // Define the StreamCodec for serialization and deserialization
    public static final StreamCodec<FriendlyByteBuf, TradingPostSetTradePriceC2SPacket> STREAM_CODEC =
            StreamCodec.of(TradingPostSetTradePriceC2SPacket::encode, TradingPostSetTradePriceC2SPacket::new);

    private final BlockPos pos;
    private final long tradePrice;

    // Constructor for sending the packet
    public TradingPostSetTradePriceC2SPacket(BlockPos pos, long tradePrice) {
        this.pos = pos;
        this.tradePrice = tradePrice;
    }

    // Constructor for decoding the packet when received
    public TradingPostSetTradePriceC2SPacket(FriendlyByteBuf buf) {
        this.pos = buf.readBlockPos();
        this.tradePrice = buf.readLong();
    }

    // Static method for serialization
    public static void encode(FriendlyByteBuf buf, TradingPostSetTradePriceC2SPacket packet) {
        buf.writeBlockPos(packet.pos);
        buf.writeLong(packet.tradePrice);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    // Handle the packet on the server side
    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (tradePrice < 0 || tradePrice > CEconomyConfig.COMMON.walletCurrencyCapacity.get()) return;

            TradingPostBlockEntity tradingPost = ServerPacketValidation.getOpenTradingPostEditor(player, pos);
            if (tradingPost != null) {
                tradingPost.setTradePrice(tradePrice);
                tradingPost.sync();

                TradingPostSetTradePriceS2CPacket.sendToTrackingPlayers(player.level(), pos, tradePrice);
            }
        });
    }

    public static void send(BlockPos pos, long tradePrice) {
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new TradingPostSetTradePriceC2SPacket(pos, tradePrice));
    }

}
