package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.main.CEconomyRef;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import java.util.UUID;

public record TradeFindRequest(UUID session, String query, int mode, int page, int locationGroup, int locationPage) implements CustomPacketPayload {
    public TradeFindRequest(UUID session, String query, int mode, int page) {
        this(session, query, mode, page, -1, 0);
    }
    public static final Type<TradeFindRequest> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "trade_find_request"));
    public static final StreamCodec<FriendlyByteBuf, TradeFindRequest> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> { buf.writeUUID(p.session); buf.writeUtf(p.query, 80); buf.writeVarInt(p.mode); buf.writeVarInt(p.page);
                buf.writeVarInt(p.locationGroup); buf.writeVarInt(p.locationPage); },
            buf -> new TradeFindRequest(buf.readUUID(), buf.readUtf(80), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) com.ashley.ceconomy.trades.TradeFinder.request(player, this);
        });
    }
}

