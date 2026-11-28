package com.ashley.ceconomy.item;

import com.ashley.ceconomy.api.currency.inventory.ICurrencyInventoryItem;
import com.ashley.ceconomy.api.currency.inventory.ItemCurrencyInventory;
import com.ashley.ceconomy.api.item.IPlaceInCurrencyContainer;
import com.ashley.ceconomy.config.CEconomyConfig;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.packet.ValuableItemsPacket;
import com.ashley.ceconomy.packet.WalletSyncPacket;
import com.ashley.ceconomy.registry.DataComponentRegistry;
import com.ashley.ceconomy.registry.ValuableItemReloadListener;
import com.ashley.ceconomy.screen.handler.WalletScreenHandler;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class WalletItem extends Item implements ICurrencyInventoryItem, IPlaceInCurrencyContainer {

    public WalletItem() {
        super(new Item.Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            // Send Valuable Items data to the player
            ValuableItemsPacket.sendToPlayer(serverPlayer, ValuableItemReloadListener.getValuableItems());

            // Get the wallet stack
            ItemStack stack = player.getItemInHand(hand);

            // Open wallet screen and ensure data is properly serialized
            serverPlayer.openMenu(new WalletMenuProvider(stack), buf -> {
                RegistryFriendlyByteBuf registryBuf = new RegistryFriendlyByteBuf(buf, serverPlayer.registryAccess());
                registryBuf.writeWithCodec(NbtOps.INSTANCE, ItemStack.CODEC, stack);
                buf.writeInt(WalletScreenHandler.walletSlot(player.getInventory(), stack));
            });

            // ✅ Force sync immediately when opening
            long savedCurrency = stack.getOrDefault(DataComponentRegistry.WALLET_CURRENCY, 0L);
            WalletSyncPacket.sendToClient(serverPlayer, stack, savedCurrency);

            if (CEconomyMain.isDebugMode()) {
                System.out.println("WalletItem: Syncing currency when opened -> " + savedCurrency);
            }
        }

        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
    }






    @Override
    public ItemCurrencyInventory getCurrencyInventory(ItemStack stack) {
        // Capacity limits new deposits; reading an existing wallet must never erase funds.
        return new ItemCurrencyInventory(
                CEconomyConfig.COMMON.walletCurrencyCapacity.get(),
                stack
        );

    }








    @Override
    public boolean consumeInCurrencyContainer(ItemStack stack) {
        ItemCurrencyInventory walletCurrencyInv = getCurrencyInventory(stack);
        long capacityLeft = walletCurrencyInv.getCurrencyCapacity() - walletCurrencyInv.getCurrency();
        return capacityLeft > 0;
    }

    @Override
    public boolean showCapacityInTooltip(ItemStack stack) {
        return true;
    }

    /**
     * MenuProvider for Wallet Screen
     */
    private static class WalletMenuProvider implements net.minecraft.world.MenuProvider {
        private final ItemStack stack;

        public WalletMenuProvider(ItemStack stack) {
            this.stack = stack;
        }

        @Override
        public net.minecraft.network.chat.Component getDisplayName() {
            return stack.getDisplayName();
        }

        @Override
        public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
            // The server menu must retain the real stack from the player's hand.
            // Serializing it here created a detached copy, so wallet changes vanished
            // as soon as the screen closed.
            return new WalletScreenHandler(id, playerInventory, stack);
        }
    }

}
