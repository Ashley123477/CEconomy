package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.api.trade.TradeQuoteService;
import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.item.WalletItem;
import com.ashley.ceconomy.screen.handler.BulkTradeScreenHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import java.util.UUID;

public record MatchingQuotePacket(BlockPos pos, int menuId, int sets, boolean commit, UUID quoteId) implements CustomPacketPayload {
    public static final Type<MatchingQuotePacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("ceconomy", "matching_quote"));
    public static final StreamCodec<FriendlyByteBuf, MatchingQuotePacket> STREAM_CODEC = StreamCodec.of(
            (buf, packet) -> { buf.writeBlockPos(packet.pos); buf.writeInt(packet.menuId); buf.writeInt(packet.sets);
                buf.writeBoolean(packet.commit); buf.writeUUID(packet.quoteId); },
            buf -> new MatchingQuotePacket(buf.readBlockPos(), buf.readInt(), buf.readInt(), buf.readBoolean(), buf.readUUID()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)
                    || !(player.containerMenu instanceof BulkTradeScreenHandler menu) || menu.containerId != menuId) return;
            var post = ServerPacketValidation.getOpenBulkTradingPost(player, pos);
            if (post == null || post.getMatchBinding() == null) return;
            if (!(CurrencyHelper.getCurrentWallet(player).getItem() instanceof WalletItem)) {
                menu.setMatchingQuote(null);
                MatchingQuoteSyncPacket.send(player, pos, menuId, commit ? 0 : sets, null,
                        "error.ceconomy.trading_post.no_wallet");
                return;
            }
            if (commit) {
                boolean success = TradeQuoteService.commit(menu.takeMatchingQuote(quoteId), post, player);
                MatchingQuoteSyncPacket.send(player, pos, menuId, 0, null, success ? "text.ceconomy.quote_completed" : "text.ceconomy.quote_stale");
            } else {
                if (!menu.allowQuoteRequest(player.serverLevel().getGameTime())) return;
                menu.setMatchingQuote(null);
                try {
                    var quote = TradeQuoteService.quote(post, player, sets);
                    menu.setMatchingQuote(quote);
                    MatchingQuoteSyncPacket.send(player, pos, menuId, sets, quote.display(), "");
                } catch (RuntimeException error) {
                    com.ashley.ceconomy.main.CEconomyMain.LOGGER.debug("Matching offer rejected: {}", error.getMessage());
                    MatchingQuoteSyncPacket.send(player, pos, menuId, sets, null, "text.ceconomy.quote_unavailable");
                }
            }
        });
    }
    public static void request(BlockPos pos, int menuId, int sets) {
        PacketDistributor.sendToServer(new MatchingQuotePacket(pos, menuId, sets, false, new UUID(0, 0)));
    }
    public static void confirm(BlockPos pos, int menuId, UUID id) {
        PacketDistributor.sendToServer(new MatchingQuotePacket(pos, menuId, 0, true, id));
    }
}
