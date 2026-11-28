package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.main.CEconomyRef;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.minecraft.server.level.ServerLevel;

public class TradingPostSetTradeStackS2CPacket implements CustomPacketPayload {

    public static final Type<TradingPostSetTradeStackS2CPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "tradingpost_set_trade_stack_s2c"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TradingPostSetTradeStackS2CPacket> STREAM_CODEC =
            StreamCodec.of(TradingPostSetTradeStackS2CPacket::encode, TradingPostSetTradeStackS2CPacket::new);

    private final BlockPos pos;
    private final ItemStack tradeStack;

    public TradingPostSetTradeStackS2CPacket(BlockPos pos, ItemStack tradeStack) {
        this.pos = pos;
        this.tradeStack = tradeStack;
    }

    // Constructor for decoding the packet when received
    public TradingPostSetTradeStackS2CPacket(RegistryFriendlyByteBuf buf) {
        this.pos = buf.readBlockPos();
        this.tradeStack = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
    }

    // Serialization
    public static void encode(RegistryFriendlyByteBuf buf, TradingPostSetTradeStackS2CPacket packet) {
        buf.writeBlockPos(packet.pos);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, packet.tradeStack);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    // Handle the packet on the client side
    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            Level world = context.player().level();

            if (world != null) {
                BlockEntity blockEntity = world.getBlockEntity(pos);

                if (blockEntity instanceof TradingPostBlockEntity tradingPost) {
                    if (CEconomyMain.isDebugMode()) {
                        System.out.println("[S2C DEBUG]: Updating client-side trade stack: " + tradeStack);
                    }
                    if (!ItemStack.matches(tradingPost.getTradeStack(), tradeStack)) {
                        tradingPost.setTradeStack(tradeStack);
                        if (CEconomyMain.isDebugMode()) {
                            System.out.println("[S2C DEBUG]: Updated client-side trade stack to: " + tradeStack);
                        }
                    } else {
                        if (CEconomyMain.isDebugMode()) {
                            System.out.println("[S2C DEBUG]: Client stack matches server, skipping update.");
                        }
                    }
                }
            }
        });
    }

    public static void sendToTrackingPlayers(Level world, BlockPos pos, ItemStack tradeStack) {
        if (!world.isClientSide && world instanceof ServerLevel serverLevel) {
            PacketDistributor.sendToPlayersTrackingChunk(
                    serverLevel,
                    serverLevel.getChunkAt(pos).getPos(),
                    new TradingPostSetTradeStackS2CPacket(pos, tradeStack)
            );
        }
    }
}
