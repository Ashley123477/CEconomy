package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.api.currency.inventory.ItemCurrencyInventory;
import com.ashley.ceconomy.api.item.ValuableItem;
import com.ashley.ceconomy.api.item.ValuableItemHelper;
import com.ashley.ceconomy.main.CEconomyRef;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class WalletWithdrawPacket implements CustomPacketPayload {

    public static final Type<WalletWithdrawPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "wallet_withdraw"));

    public static final StreamCodec<FriendlyByteBuf, WalletWithdrawPacket> STREAM_CODEC =
            StreamCodec.of(WalletWithdrawPacket::encode, WalletWithdrawPacket::new);

    private final String itemKey;
    private final long expectedValue;
    private final int count;

    // Constructor for sending the packet
    public WalletWithdrawPacket(String itemKey, long expectedValue, int count) {
        this.itemKey = itemKey;
        this.expectedValue = expectedValue;
        this.count = count;
    }

    // Constructor for decoding the packet when received
    public WalletWithdrawPacket(FriendlyByteBuf buf) {
        this.itemKey = buf.readUtf(100);
        this.expectedValue = buf.readLong();
        this.count = buf.readInt();
    }

    // Serialization
    public static void encode(FriendlyByteBuf buf, WalletWithdrawPacket packet) {
        buf.writeUtf(packet.itemKey, 100);
        buf.writeLong(packet.expectedValue);
        buf.writeInt(packet.count);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    // Handle the packet when received on the server
    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (!(player.containerMenu instanceof com.ashley.ceconomy.screen.handler.WalletScreenHandler handler)
                    || !handler.stillValid(player)) return;

            int count = this.count;
            if (count < 1 || count > 576) return;
            ValuableItem valuableItem = ValuableItemHelper.getValuableItemByKey(itemKey);
            if (valuableItem == null || !valuableItem.canWalletDeposit() || valuableItem.getValue() <= 0
                    || valuableItem.getValue() != expectedValue) {
                ValuableItemsPacket.sendToPlayer(player, com.ashley.ceconomy.registry.ValuableItemReloadListener.getValuableItems());
                handler.sendSyncPacket(player);
                return;
            }

            try {
                long cost = Math.multiplyExact(valuableItem.getValue(), (long) count);
                if (cost <= 0) return;
                ItemCurrencyInventory walletCurrencyInv = handler.getCurrencyInventory();

                if (walletCurrencyInv.canWithdrawCurrency(cost)) {
                    walletCurrencyInv.withdrawCurrency(cost);

                    // Hand out coins in max-size stacks: a single stack above the item's max (and the
                    // 99 the ItemStack codec allows) cannot be saved if it ends up dropped on the ground.
                    int maxStack = Math.max(1, new ItemStack(valuableItem.getItem()).getMaxStackSize());
                    int remaining = count;
                    while (remaining > 0) {
                        int give = Math.min(remaining, maxStack);
                        remaining -= give;
                        ItemStack coinStack = new ItemStack(valuableItem.getItem(), give);
                        if (!player.getInventory().add(coinStack) && !coinStack.isEmpty()) {
                            player.drop(coinStack, false);
                        }
                    }
                } else {
                    player.displayClientMessage(Component.translatable("error.ceconomy.insufficient_funds"), true);
                }
            } catch (ArithmeticException ignored) {
                // Reject a client-supplied quantity whose price would overflow.
            }
        });
    }

    public static void send(ValuableItem item, int count) {
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new WalletWithdrawPacket(item.getItemKey(), item.getValue(), count));
    }

}
