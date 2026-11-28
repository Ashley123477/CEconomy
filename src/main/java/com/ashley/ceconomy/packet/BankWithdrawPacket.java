package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.api.currency.inventory.ItemCurrencyInventory;
import com.ashley.ceconomy.block.entity.BankBlockEntity;
import com.ashley.ceconomy.item.WalletItem;
import com.ashley.ceconomy.main.CEconomyRef;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class BankWithdrawPacket implements CustomPacketPayload {

    // 1. Define the packet type using ResourceLocation
    public static final Type<BankWithdrawPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "bank_withdraw"));

    // 2. Define the StreamCodec for serialization and deserialization
    public static final StreamCodec<FriendlyByteBuf, BankWithdrawPacket> STREAM_CODEC =
            StreamCodec.of(BankWithdrawPacket::encode, BankWithdrawPacket::new);

    private final BlockPos pos;
    private final long transactionAmount;

    // 3. Constructor for sending the packet
    public BankWithdrawPacket(BlockPos pos, long transactionAmount) {
        this.pos = pos;
        this.transactionAmount = transactionAmount;
    }

    // 4. Constructor for decoding the packet when received
    public BankWithdrawPacket(FriendlyByteBuf buf) {
        this.pos = buf.readBlockPos();
        this.transactionAmount = buf.readLong();
    }

    // 5. Serialize the data (write to buffer)
    public static void encode(FriendlyByteBuf buf, BankWithdrawPacket packet) {
        buf.writeBlockPos(packet.pos);
        buf.writeLong(packet.transactionAmount);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    // 6. Handle the packet on the server side
    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (transactionAmount <= 0) return;

            BankBlockEntity bank = ServerPacketValidation.getOpenBank(player, pos);
            if (bank != null) {

                if (bank.inventory.getStackInSlot(BankBlockEntity.WALLET_SLOT).getItem() instanceof WalletItem walletItem) {
                    ItemCurrencyInventory walletCurrencyInv = walletItem.getCurrencyInventory(
                            bank.inventory.getStackInSlot(BankBlockEntity.WALLET_SLOT)
                    );
                    // Transfer from bank to wallet
                    CurrencyHelper.transferOrFillCurrency(bank.getCurrencyInventory(), walletCurrencyInv, transactionAmount);
                }

                bank.setChanged();
                BankSyncPacket.sendToClient(bank, bank.getCurrencyInventory().getCurrency(), bank.getRemainingDeposit());
            }
        });
    }
}
