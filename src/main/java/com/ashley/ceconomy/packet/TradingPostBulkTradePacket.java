package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.api.general.TradeHelper;
import com.ashley.ceconomy.api.trade.OrdinaryTradeService;
import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.ceconomy.main.CEconomyRef;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class TradingPostBulkTradePacket implements CustomPacketPayload {

    // 1. Define the packet type using ResourceLocation
    public static final Type<TradingPostBulkTradePacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "trading_post_bulk_trade"));

    // 2. Define the StreamCodec for serialization and deserialization
    public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, TradingPostBulkTradePacket> STREAM_CODEC =
            StreamCodec.of(TradingPostBulkTradePacket::encode, TradingPostBulkTradePacket::new);

    private final BlockPos pos;
    private final int sets;
    // Terms shown on the client's screen; the server refuses the trade if they no longer hold.
    private final OrdinaryTradeService.ExpectedTerms expected;
    // True for a plain right-click on the post (no bulk menu open).
    private final boolean click;

    // 3. Constructor for sending the packet
    public TradingPostBulkTradePacket(BlockPos pos, int sets, OrdinaryTradeService.ExpectedTerms expected, boolean click) {
        this.pos = pos;
        this.sets = sets;
        this.expected = expected;
        this.click = click;
    }

    // 4. Constructor for decoding the packet when received
    public TradingPostBulkTradePacket(net.minecraft.network.RegistryFriendlyByteBuf buf) {
        this.pos = buf.readBlockPos();
        this.sets = buf.readInt();
        this.expected = new OrdinaryTradeService.ExpectedTerms(buf.readLong(), buf.readInt(), buf.readBoolean(),
                net.minecraft.world.item.ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
        this.click = buf.readBoolean();
    }

    // 5. Serialize the data (write to buffer)
    public static void encode(net.minecraft.network.RegistryFriendlyByteBuf buf, TradingPostBulkTradePacket packet) {
        buf.writeBlockPos(packet.pos);
        buf.writeInt(packet.sets);
        buf.writeLong(packet.expected.price());
        buf.writeInt(packet.expected.amount());
        buf.writeBoolean(packet.expected.buyMode());
        net.minecraft.world.item.ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, packet.expected.item());
        buf.writeBoolean(packet.click);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    // 6. Handle the packet on the server side
    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (sets < 1 || sets > 1000) return;

            if (CEconomyMain.isDebugMode()) {
                System.out.println("[DEBUG] Packet received on server.");
                System.out.println("[DEBUG] BlockPos: " + pos + ", Sets: " + sets + ", Player: " + player.getName().getString());
            }

            TradingPostBlockEntity tradingPost;
            if (click) {
                // Distance, access and level checks are repeated in OrdinaryTradeService.
                if (sets != 1 || !player.level().isLoaded(pos)) return;
                tradingPost = player.level().getBlockEntity(pos) instanceof TradingPostBlockEntity post ? post : null;
            } else {
                tradingPost = ServerPacketValidation.getOpenBulkTradingPost(player, pos);
            }
            if (tradingPost != null && tradingPost.isTradeValid()) {
                if (tradingPost.getMatchBinding() != null) return;
                if (CEconomyMain.isDebugMode()) {
                    System.out.println("[DEBUG] TradingPostBlockEntity found. Handling trade...");
                }
                try {
                    int totalAmount = Math.multiplyExact(sets, tradingPost.getTradeAmount());
                    TradeHelper.handleTrade(tradingPost, totalAmount, player, expected);
                } catch (ArithmeticException ignored) {
                    // Reject totals that cannot be represented by the transaction types.
                }
            }
        });
    }

    // 7. Send the packet from client to server
    public static void send(TradingPostBlockEntity post, int sets) {
        PacketDistributor.sendToServer(new TradingPostBulkTradePacket(post.getBlockPos(), sets,
                OrdinaryTradeService.ExpectedTerms.of(post, sets), false));
    }

    public static void sendClick(TradingPostBlockEntity post) {
        PacketDistributor.sendToServer(new TradingPostBulkTradePacket(post.getBlockPos(), 1,
                OrdinaryTradeService.ExpectedTerms.of(post, 1), true));
    }
}
