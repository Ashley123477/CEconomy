package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.main.CEconomyRef;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class TradingPostSetTradeStackC2SPacket implements CustomPacketPayload {

    // Define the packet type using ResourceLocation
    public static final Type<TradingPostSetTradeStackC2SPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "tradingpost_set_trade_stack_c2s"));

    // Define the StreamCodec for serialization and deserialization
    public static final StreamCodec<RegistryFriendlyByteBuf, TradingPostSetTradeStackC2SPacket> STREAM_CODEC =
            StreamCodec.of(TradingPostSetTradeStackC2SPacket::encode, TradingPostSetTradeStackC2SPacket::new);

    private final BlockPos pos;
    private final ItemStack tradeStack;

    // Constructor for sending the packet
    public TradingPostSetTradeStackC2SPacket(BlockPos pos, ItemStack tradeStack) {
        this.pos = pos;
        this.tradeStack = tradeStack;
    }

    // Constructor for decoding the packet when received
    public TradingPostSetTradeStackC2SPacket(RegistryFriendlyByteBuf buf) {
        this.pos = buf.readBlockPos();
        this.tradeStack = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
    }

    // Serialization
    public static void encode(RegistryFriendlyByteBuf buf, TradingPostSetTradeStackC2SPacket packet) {
        buf.writeBlockPos(packet.pos);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, packet.tradeStack);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    // Handle the packet on the server side
    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            TradingPostBlockEntity tradingPost = ServerPacketValidation.getOpenTradingPostEditor(player, pos);
            if (tradingPost != null) {
                if (CEconomyMain.isDebugMode()) {
                    System.out.println("[C2S DEBUG]: Received ItemStack: " + tradeStack);
                }
                ItemStack normalizedStack = tradeStack.isEmpty() ? ItemStack.EMPTY : tradeStack.copyWithCount(1);
                tradingPost.setTradeStack(normalizedStack);
                tradingPost.sync();

                TradingPostSetTradeStackS2CPacket.sendToTrackingPlayers(player.level(), pos, normalizedStack);
            }
        });
    }

    public static void send(BlockPos pos, ItemStack tradeStack) {
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new TradingPostSetTradeStackC2SPacket(pos, tradeStack));
    }
}
