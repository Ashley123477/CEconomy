package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.api.currency.inventory.EnderCurrencyInventory;
import com.ashley.ceconomy.api.currency.inventory.ItemCurrencyInventory;
import com.ashley.ceconomy.item.WalletItem;
import com.ashley.ceconomy.main.CEconomyRef;
import com.ashley.ceconomy.screen.handler.EnderBankScreenHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class EnderBankWithdrawPacket implements CustomPacketPayload {

    // 1. Define the packet type using ResourceLocation
    public static final Type<EnderBankWithdrawPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "ender_bank_withdraw"));

    // 2. Define the StreamCodec for serialization and deserialization
    public static final StreamCodec<FriendlyByteBuf, EnderBankWithdrawPacket> STREAM_CODEC =
            StreamCodec.of(EnderBankWithdrawPacket::encode, EnderBankWithdrawPacket::new);

    private final long transactionAmount;

    // 3. Constructor for sending the packet
    public EnderBankWithdrawPacket(long transactionAmount) {
        this.transactionAmount = transactionAmount;
    }

    // 4. Constructor for decoding the packet when received
    public EnderBankWithdrawPacket(FriendlyByteBuf buf) {
        this.transactionAmount = buf.readLong();
    }

    // 5. Serialize the data (write to buffer)
    public static void encode(FriendlyByteBuf buf, EnderBankWithdrawPacket packet) {
        buf.writeLong(packet.transactionAmount);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || transactionAmount <= 0) return;
            EnderBankScreenHandler handler = ServerPacketValidation.getOpenEnderBank(player);
            if (handler == null) return;
            ItemStack walletStack = handler.getWalletStack();
            if (!(walletStack.getItem() instanceof WalletItem walletItem)) return;
            ItemCurrencyInventory walletInventory = walletItem.getCurrencyInventory(walletStack);
            EnderCurrencyInventory bankInventory = handler.getEnderCurrencyInventory();
            CurrencyHelper.transferOrFillCurrency(bankInventory, walletInventory, transactionAmount);
            player.getInventory().setChanged();
            handler.broadcastChanges();
            PacketDistributor.sendToPlayer(player, new EnderBankSyncPacket(bankInventory.getCurrency()));
        });
    }

    public static void send(long transactionAmount) {
        EnderBankWithdrawPacket packet = new EnderBankWithdrawPacket(transactionAmount);
        PacketDistributor.sendToServer(packet);  // This sends the packet to the server
    }

}
