package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.ceconomy.main.CEconomyRef;
import com.ashley.ceconomy.screen.handler.EditTradeScreenHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class TradingPostOpenEditTrade implements CustomPacketPayload {

    // 1. Define the packet type using ResourceLocation
    public static final Type<TradingPostOpenEditTrade> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "trading_post_open_edit_trade"));

    // 2. Define the StreamCodec for serialization and deserialization
    public static final StreamCodec<FriendlyByteBuf, TradingPostOpenEditTrade> STREAM_CODEC =
            StreamCodec.of(TradingPostOpenEditTrade::encode, TradingPostOpenEditTrade::new);

    private final BlockPos pos;

    // 3. Constructor for sending the packet
    public TradingPostOpenEditTrade(BlockPos pos) {
        this.pos = pos;
    }

    // 4. Constructor for decoding the packet when received
    public TradingPostOpenEditTrade(FriendlyByteBuf buf) {
        this.pos = buf.readBlockPos();
    }

    // 5. Serialize the data (write to buffer)
    public static void encode(FriendlyByteBuf buf, TradingPostOpenEditTrade packet) {
        buf.writeBlockPos(packet.pos);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    // 6. Handle the packet on the server side
    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            TradingPostBlockEntity tradingPost = ServerPacketValidation.getOpenBulkTradingPostEditor(player, pos);
            if (tradingPost != null) {
                // Open the Edit Trade screen for the player
                player.openMenu(new MenuProvider() {
                    @Override
                    public net.minecraft.network.chat.Component getDisplayName() {
                        return net.minecraft.network.chat.Component.translatable("screen.ceconomy.edit_trade");
                    }

                    @Override
                    public AbstractContainerMenu createMenu(int syncId, net.minecraft.world.entity.player.Inventory inventory, net.minecraft.world.entity.player.Player player) {
                        return new EditTradeScreenHandler(syncId, inventory, tradingPost);
                    }
                }, extraBuf -> extraBuf.writeBlockPos(pos));
            }
        });
    }

    // 7. Send the packet from client to server
    public static void send(BlockPos pos) {
        PacketDistributor.sendToServer(new TradingPostOpenEditTrade(pos));
    }
}
