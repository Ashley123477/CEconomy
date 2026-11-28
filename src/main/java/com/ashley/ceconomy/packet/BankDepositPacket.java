package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.api.currency.inventory.ItemCurrencyInventory;
import com.ashley.ceconomy.block.entity.BankBlockEntity;
import com.ashley.ceconomy.item.WalletItem;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.main.CEconomyRef;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.minecraft.network.codec.StreamCodec;

public class BankDepositPacket implements CustomPacketPayload {

    public static final Type<BankDepositPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "bank_deposit"));

    // Define the StreamCodec for serialization and deserialization
    public static final StreamCodec<FriendlyByteBuf, BankDepositPacket> STREAM_CODEC =
            StreamCodec.of(BankDepositPacket::encode, BankDepositPacket::new);

    private final BlockPos pos;
    private final long transactionAmount;

    // Constructor for sending the packet
    public BankDepositPacket(BlockPos pos, long transactionAmount) {
        this.pos = pos;
        this.transactionAmount = transactionAmount;
    }

    // Constructor for decoding the packet when received
    public BankDepositPacket(FriendlyByteBuf buf) {
        this.pos = buf.readBlockPos();
        this.transactionAmount = buf.readLong();
    }

    // Static method for serialization
    public static void encode(FriendlyByteBuf buf, BankDepositPacket packet) {
        buf.writeBlockPos(packet.pos);
        buf.writeLong(packet.transactionAmount);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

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
                    CurrencyHelper.transferOrFillCurrency(walletCurrencyInv, bank.getCurrencyInventory(), transactionAmount);
                }

                bank.setChanged();
                BankSyncPacket.sendToClient(bank, bank.getCurrencyInventory().getCurrency(), bank.getRemainingDeposit());
            }
        });
    }
}
