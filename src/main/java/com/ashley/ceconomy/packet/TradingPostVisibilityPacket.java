package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.main.CEconomyRef;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record TradingPostVisibilityPacket(BlockPos pos, boolean hidden) implements CustomPacketPayload {
    public static final Type<TradingPostVisibilityPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "tradingpost_visibility"));
    public static final StreamCodec<FriendlyByteBuf, TradingPostVisibilityPacket> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> { buf.writeBlockPos(p.pos); buf.writeBoolean(p.hidden); },
            buf -> new TradingPostVisibilityPacket(buf.readBlockPos(), buf.readBoolean()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                var post = ServerPacketValidation.getOpenTradingPostEditor(player, pos);
                if (post != null) post.setHiddenFromFind(hidden);
            }
        });
    }
}

