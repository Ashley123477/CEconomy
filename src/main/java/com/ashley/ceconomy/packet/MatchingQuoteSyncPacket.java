package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.api.trade.TradeQuoteService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record MatchingQuoteSyncPacket(BlockPos pos, int menuId, int sets, TradeQuoteService.Display display, String status) implements CustomPacketPayload {
    public static final Type<MatchingQuoteSyncPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("ceconomy", "matching_quote_sync"));
    public static final StreamCodec<FriendlyByteBuf, MatchingQuoteSyncPacket> STREAM_CODEC = StreamCodec.of(
            (buf, packet) -> {
                buf.writeBlockPos(packet.pos); buf.writeInt(packet.menuId); buf.writeInt(packet.sets); buf.writeBoolean(packet.display != null);
                if (packet.display != null) { var d = packet.display; buf.writeUUID(d.id()); buf.writeInt(d.quantity());
                    buf.writeLong(d.price()); buf.writeUtf(d.label(), 128); buf.writeInt(d.lifetimeTicks()); }
                buf.writeUtf(packet.status, 128);
            }, buf -> {
                var pos = buf.readBlockPos(); int menuId = buf.readInt(); int sets = buf.readInt();
                var display = buf.readBoolean() ? new TradeQuoteService.Display(buf.readUUID(), buf.readInt(), buf.readLong(), buf.readUtf(128), buf.readInt()) : null;
                return new MatchingQuoteSyncPacket(pos, menuId, sets, display, buf.readUtf(128));
            });
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public void handle(IPayloadContext context) { context.enqueueWork(() -> ClientPacketHandlers.matchingQuote(this)); }
    public static void send(ServerPlayer player, BlockPos pos, int menuId, int sets, TradeQuoteService.Display display, String status) {
        PacketDistributor.sendToPlayer(player, new MatchingQuoteSyncPacket(pos, menuId, sets, display, status));
    }
}
