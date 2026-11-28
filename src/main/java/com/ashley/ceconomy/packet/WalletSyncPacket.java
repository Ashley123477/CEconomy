package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.main.CEconomyRef;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class WalletSyncPacket implements CustomPacketPayload {

    public static final Type<WalletSyncPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "wallet_sync"));

    public static final StreamCodec<FriendlyByteBuf, WalletSyncPacket> STREAM_CODEC =
            StreamCodec.of(WalletSyncPacket::encode, WalletSyncPacket::new);

    private final ItemStack walletStack;
    private final long currency;

    public WalletSyncPacket(ItemStack walletStack, long currency) {
        this.walletStack = walletStack;
        this.currency = currency;
    }

    // Updated constructor to use RegistryFriendlyByteBuf
    public WalletSyncPacket(FriendlyByteBuf buf) {
        this.walletStack = SimpleItemStackCodec.read(buf);
        this.currency = buf.readLong();
    }

    // Updated encode method to use RegistryFriendlyByteBuf
    public static void encode(FriendlyByteBuf buf, WalletSyncPacket packet) {
        SimpleItemStackCodec.write(buf, packet.walletStack);
        buf.writeLong(packet.currency);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            WalletSyncPacketClientHandler.handleClient(walletStack, currency);
            if (CEconomyMain.isDebugMode()) {
                System.out.println("WalletSyncPacket: Updated wallet on client with currency: " + currency);
            }
        });
    }

    public static void sendToClient(ServerPlayer serverPlayer, ItemStack walletStack, long currency) {
        PacketDistributor.sendToPlayer(serverPlayer, new WalletSyncPacket(walletStack, currency));
    }
}
