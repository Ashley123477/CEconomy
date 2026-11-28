package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.api.currency.inventory.ItemCurrencyInventory;
import com.ashley.ceconomy.api.item.ValuableItem;
import com.ashley.ceconomy.api.item.ValuableItemHelper;
import com.ashley.ceconomy.screen.handler.WalletScreenHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;  // Updated import
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import com.ashley.ceconomy.main.CEconomyRef;

public class WalletDepositPacket implements CustomPacketPayload {

    // Packet type
    public static final Type<WalletDepositPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "wallet_deposit"));

    // StreamCodec for encoding/decoding
    public static final StreamCodec<FriendlyByteBuf, WalletDepositPacket> STREAM_CODEC =
            StreamCodec.of(WalletDepositPacket::encode, WalletDepositPacket::new);

    private final int slotIndex;

    public WalletDepositPacket(int slotIndex) {
        this.slotIndex = slotIndex;
    }

    // Decoder
    public WalletDepositPacket(FriendlyByteBuf buf) {
        this.slotIndex = buf.readInt();
    }

    // Encoder
    public static void encode(FriendlyByteBuf buf, WalletDepositPacket packet) {
        buf.writeInt(packet.slotIndex);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    // Handle packet logic
    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (player == null) {
                return;
            }

            if (player.containerMenu instanceof WalletScreenHandler handler) {
                if (!handler.stillValid(player)) return;

                // Access wallet inventory
                Container walletInv = handler.getWalletInventory();
                if (slotIndex < 0 || slotIndex >= walletInv.getContainerSize()) return;
                ItemStack slotStack = walletInv.getItem(slotIndex);

                if (!slotStack.isEmpty()) {
                    // Retrieve the valuable item using BuiltInRegistries
                    ValuableItem valuableItem = ValuableItemHelper.getValuableItemByKey(
                            BuiltInRegistries.ITEM.getKey(slotStack.getItem()).toString()
                    );

                    if (valuableItem != null) {
                        // Deposit the item's value into the wallet
                        ItemCurrencyInventory walletCurrencyInv = handler.getCurrencyInventory();
                        try {
                            long deposit = Math.multiplyExact(valuableItem.getValue(), (long) slotStack.getCount());
                            if (!walletCurrencyInv.canDepositCurrency(deposit)) return;
                            walletCurrencyInv.depositCurrency(deposit);
                        } catch (ArithmeticException ignored) {
                            return;
                        }

                        // Clear the slot and notify inventory changes
                        walletInv.setItem(slotIndex, ItemStack.EMPTY);
                        walletInv.setChanged();

                        // Sync changes back to the client
                        player.containerMenu.broadcastChanges();
                    }
                }
            }
        });
    }
}
