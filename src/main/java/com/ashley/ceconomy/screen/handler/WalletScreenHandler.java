package com.ashley.ceconomy.screen.handler;

import com.ashley.ceconomy.api.currency.inventory.ItemCurrencyInventory;
import com.ashley.ceconomy.api.item.ValuableItem;
import com.ashley.ceconomy.api.item.ValuableItemHelper;
import com.ashley.ceconomy.config.CEconomyConfig;
import com.ashley.ceconomy.item.WalletItem;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.packet.WalletSyncPacket;
import com.ashley.ceconomy.registry.DataComponentRegistry;
import com.ashley.ceconomy.registry.ScreenHandlerTypeRegistry;
import com.ashley.ceconomy.screen.handler.slot.ValuableItemSlot;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

public class WalletScreenHandler extends AbstractContainerMenu {

    private final ItemStack walletStack;
    private final int openWalletSlot;
    private long lastSyncedCurrency = Long.MIN_VALUE;
    private final Container walletInv;
    private final Player player;
    private final ItemCurrencyInventory walletCurrencyInv;
    private boolean processingSlot = false;

    public WalletScreenHandler(int syncId, Inventory playerInventory, FriendlyByteBuf data) {
        this(syncId, playerInventory, readWalletStack(playerInventory, data), data.readInt());
    }

    public WalletScreenHandler(int syncId, Inventory playerInventory, ItemStack walletStack) {
        this(syncId, playerInventory, walletStack, walletSlot(playerInventory, walletStack));
    }

    private WalletScreenHandler(int syncId, Inventory playerInventory, ItemStack walletStack, int openWalletSlot) {
        super(ScreenHandlerTypeRegistry.WALLET.get(), syncId);
        this.walletStack = walletStack;
        this.openWalletSlot = openWalletSlot;

        // Assign inventory and player
        this.walletInv = new SimpleContainer(1);
        this.player = playerInventory.player;

        long walletCapacity = CEconomyConfig.COMMON.walletCurrencyCapacity.get();
        this.walletCurrencyInv = new ItemCurrencyInventory(walletCapacity, walletStack);

        // Add slots for wallet and player inventory
        this.addSlot(new ValuableItemSlot(walletInv, 0, 17, 35, walletCurrencyInv, walletStack, !playerInventory.player.level().isClientSide));
        this.addPlayerInventory(playerInventory, 77);

        // Sync with the client
        sendSlotSyncToClient(player);
    }

    private static ItemStack readWalletStack(Inventory playerInventory, FriendlyByteBuf data) {
        if (data == null || !data.isReadable()) {
            CEconomyMain.LOGGER.warn("WalletScreenHandler: Received empty menu data; using an empty stack.");
            return ItemStack.EMPTY;
        }

        RegistryFriendlyByteBuf registryBuf = new RegistryFriendlyByteBuf(
                data,
                playerInventory.player.level().registryAccess()
        );
        return registryBuf.readWithCodec(NbtOps.INSTANCE, ItemStack.CODEC, NbtAccounter.unlimitedHeap());
    }



    public Container getWalletInventory() {
        return walletInv;
    }

    public Player getPlayer() {
        return this.player;
    }

    public void sendSyncPacket(ServerPlayer serverPlayer) {
        WalletSyncPacket packet = new WalletSyncPacket(walletStack, walletCurrencyInv.getCurrency());
        PacketDistributor.sendToPlayer(serverPlayer, packet);
        if (CEconomyMain.isDebugMode()) {
            System.out.println("WalletScreenHandler: Sending sync packet -> Currency: " + walletCurrencyInv.getCurrency());
        }
    }

    public void sendSlotSyncToClient(Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            WalletSyncPacket packet = new WalletSyncPacket(walletStack, walletCurrencyInv.getCurrency());
            PacketDistributor.sendToPlayer(serverPlayer, packet);
            if (CEconomyMain.isDebugMode()) {
                System.out.println("WalletScreenHandler: Synced slot to client -> Currency: " + walletCurrencyInv.getCurrency());
            }
        }
    }

    public void syncSlotToClient(Player player, int slotIndex) {
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.connection.send(
                    new ClientboundContainerSetSlotPacket(this.containerId, 0, slotIndex, this.getSlot(slotIndex).getItem())
            );
            if (CEconomyMain.isDebugMode()) {
                System.out.println("WalletScreenHandler: Synced slot " + slotIndex + " to client. Current item: " + this.getSlot(slotIndex).getItem());
            }
        }
    }



    public void updateWalletState(ItemStack walletStack, long currency) {
        this.walletStack.setCount(walletStack.getCount()); // Sync item count
        this.walletCurrencyInv.setCurrency(currency); // Sync currency
        broadcastChanges();
    }

    private void addPlayerInventory(Inventory playerInventory, int yOffset) {
        for (int row = 0; row < 3; ++row) {
            for (int col = 0; col < 9; ++col) {
                addSlot(walletSafePlayerSlot(playerInventory, col + row * 9 + 9, 8 + col * 18, yOffset + row * 18));
            }
        }
        for (int col = 0; col < 9; ++col) {
            addSlot(walletSafePlayerSlot(playerInventory, col, 8 + col * 18, yOffset + 58));
        }
    }

    public static int walletSlot(Inventory inventory, ItemStack wallet) {
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i) == wallet) return i;
        }
        return -1;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        long currency = walletCurrencyInv.getCurrency();
        if (player instanceof ServerPlayer serverPlayer && currency != lastSyncedCurrency) {
            sendSyncPacket(serverPlayer);
            lastSyncedCurrency = currency;
        }
    }

    private Slot walletSafePlayerSlot(Inventory inventory, int index, int x, int y) {
        return new Slot(inventory, index, x, y) {
            @Override public boolean mayPickup(Player player) { return index != openWalletSlot && getItem() != walletStack; }
            @Override public boolean mayPlace(ItemStack stack) { return index != openWalletSlot && getItem() != walletStack; }
        };
    }

    public ItemCurrencyInventory getCurrencyInventory() {
        return walletCurrencyInv;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);

        // Only write the currency back on the server; on the client this would touch
        // the mirrored wallet stack and container mirror.
        if (player.level().isClientSide) {
            return;
        }

        if (!walletStack.isEmpty() && player instanceof ServerPlayer serverPlayer) {
            WalletItem walletItem = (WalletItem) walletStack.getItem();

            // ✅ Store currency properly
            long newCurrency = walletCurrencyInv.getCurrency();
            walletItem.getCurrencyInventory(walletStack).setCurrency(newCurrency);
            walletStack.set(DataComponentRegistry.WALLET_CURRENCY.get(), newCurrency);
            player.getInventory().setChanged();

            if (CEconomyMain.isDebugMode()) {
                System.out.println("WalletScreenHandler: Persistently saved currency -> " + newCurrency);
            }

            // ✅ Sync with client
            WalletSyncPacket.sendToClient(serverPlayer, walletStack, newCurrency);
        }

        if (!player.level().isClientSide) {
            clearContainer(player, walletInv);
        }
    }







    @Override
    public void clicked(int slotIndex, int button, ClickType clickType, Player player) {
        // Number-key swaps can pull directly from a hotbar/offhand slot without mayPickup.
        if (clickType == ClickType.SWAP && (button >= 0 && button < 9 || button == 40)
                && (button == openWalletSlot || player.getInventory().getItem(button) == walletStack)) return;
        super.clicked(slotIndex, button, clickType, player);

        if (!player.level().isClientSide && slotIndex >= 0 && slotIndex < walletInv.getContainerSize()) {
            ItemStack slotStack = walletInv.getItem(slotIndex);

            // Let ValuableItemSlot handle deposits
            if (!slotStack.isEmpty()) {
                if (CEconomyMain.isDebugMode()) {
                System.out.println("WalletScreenHandler: Slot clicked, stack: " + slotStack);
            }
                }
        }
    }


    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack originalStack = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (!slot.mayPickup(player)) return ItemStack.EMPTY;

        if (slot != null && slot.hasItem()) {
            ItemStack stackInSlot = slot.getItem();
            originalStack = stackInSlot.copy();

            // If the clicked slot is the wallet slot
            if (index == 0) {
                // Move coins out of the wallet slot into the player's inventory
                if (!this.moveItemStackTo(stackInSlot, 1, this.slots.size(), true)) {
                    return ItemStack.EMPTY; // Exit if the move fails
                }
            } else {
                // If the clicked slot is not the wallet slot, try to move it into the wallet slot
                if (!this.moveItemStackTo(stackInSlot, 0, 1, false)) {
                    return ItemStack.EMPTY; // Exit if the move fails
                }
            }

            // If the stack is empty after the move, clear the slot
            if (stackInSlot.isEmpty()) {
                slot.set(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }

        return originalStack;
    }












    @Override
    public boolean stillValid(Player player) {
        if (walletStack == null || walletStack.isEmpty()) return false;
        if (player.level().isClientSide) return true;
        return openWalletSlot >= 0 && openWalletSlot < player.getInventory().getContainerSize()
                && player.getInventory().getItem(openWalletSlot) == walletStack;
    }

    public ItemStack getWalletStack() {
        return walletStack;
    }
}
