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

public class TradingPostSetBuyModeC2SPacket implements CustomPacketPayload {

    public static final Type<TradingPostSetBuyModeC2SPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "tradingpost_set_buy_mode"));

    public static final StreamCodec<FriendlyByteBuf, TradingPostSetBuyModeC2SPacket> STREAM_CODEC =
            StreamCodec.of(TradingPostSetBuyModeC2SPacket::encode, TradingPostSetBuyModeC2SPacket::new);

    private final BlockPos pos;
    private final boolean buyMode;

    public TradingPostSetBuyModeC2SPacket(BlockPos pos, boolean buyMode) {
        this.pos = pos;
        this.buyMode = buyMode;
    }

    public TradingPostSetBuyModeC2SPacket(FriendlyByteBuf buf) {
        this.pos = buf.readBlockPos();
        this.buyMode = buf.readBoolean();
    }

    public static void encode(FriendlyByteBuf buf, TradingPostSetBuyModeC2SPacket packet) {
        buf.writeBlockPos(packet.pos);
        buf.writeBoolean(packet.buyMode);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            TradingPostBlockEntity tradingPost = ServerPacketValidation.getOpenTradingPostEditor(player, pos);
            if (tradingPost != null) {
                tradingPost.setBuyMode(buyMode);
                tradingPost.sync();

                TradingPostSetBuyModeS2CPacket.sendToClient(player, pos, buyMode);
            }
        });
    }

    public static void send(BlockPos pos, boolean buyMode) {
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new TradingPostSetBuyModeC2SPacket(pos, buyMode));
    }

}
