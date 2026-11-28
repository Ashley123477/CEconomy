package com.ashley.ceconomy.screen.handler;

import com.ashley.ceconomy.api.currency.inventory.EnderCurrencyInventory;
import com.ashley.ceconomy.api.currency.inventory.ItemCurrencyInventory;
import com.ashley.ceconomy.api.screen.handler.BaseScreenHandler;
import com.ashley.ceconomy.block.entity.EnderBankBlockEntity;
import com.ashley.ceconomy.config.CEconomyConfig;
import com.ashley.ceconomy.item.WalletItem;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.packet.EnderBankSyncPacket;
import com.ashley.ceconomy.registry.DataComponentRegistry;
import com.ashley.ceconomy.registry.ScreenHandlerTypeRegistry;
import com.ashley.ceconomy.screen.handler.slot.ValuableItemSlot;
import com.ashley.ceconomy.screen.handler.slot.WalletSlot;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

public class EnderBankScreenHandler extends BaseScreenHandler {

    private final EnderCurrencyInventory enderCurrencyInventory;
    private final EnderBankBlockEntity blockEntity;
    private final SimpleContainer container;
    private final Player player;
    private long lastSyncedCurrency = Long.MIN_VALUE;
    long walletCapacity = CEconomyConfig.COMMON.walletCurrencyCapacity.get(); // Assuming this is how your config retrieves the value

    public EnderBankScreenHandler(int syncId, Inventory playerInventory, EnderBankBlockEntity blockEntity) {
        super(ScreenHandlerTypeRegistry.ENDER_BANK.get(), syncId);
        this.enderCurrencyInventory = blockEntity.getCurrencyInventory(playerInventory.player);
        this.blockEntity = blockEntity;
        this.player = playerInventory.player;
        this.container = new SimpleContainer(2);

        // Ender Bank Slots
        addSlot(new WalletSlot(container, 0, 26, 19)); // Wallet slot
        addSlot(new ValuableItemSlot(container, 1, 26, 56, enderCurrencyInventory, ItemStack.EMPTY, !playerInventory.player.level().isClientSide)); // Valuable item slot

        // Player Inventory Slots
        for (int row = 0; row < 3; ++row) {
            for (int col = 0; col < 9; ++col) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 89 + row * 18));
            }
        }

        // Player Hotbar Slots
        for (int col = 0; col < 9; ++col) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, 147));
        }
    }

    public ItemStack getWalletStack() {
        return container.getItem(0); // Assuming the wallet is stored in slot 0
    }

    // Constructor for IContainerFactory compatibility
    public EnderBankScreenHandler(int syncId, Inventory playerInventory, FriendlyByteBuf data) {
        super(ScreenHandlerTypeRegistry.ENDER_BANK.get(), syncId);

        // Resolve the block entity defensively: on the client the block may already be
        // gone or of the wrong type when the open-screen packet is processed.
        BlockPos pos = data.readBlockPos();
        BlockEntity blockEntity = playerInventory.player.getCommandSenderWorld().getBlockEntity(pos);
        if (blockEntity instanceof EnderBankBlockEntity enderBankBlockEntity) {
            this.blockEntity = enderBankBlockEntity;
        } else {
            CEconomyMain.LOGGER.warn("EnderBankScreenHandler: Block entity at " + pos + " is not an EnderBankBlockEntity ("
                    + (blockEntity == null ? "null" : blockEntity.getClass().getSimpleName())
                    + "); opening menu with a null block entity");
            this.blockEntity = null;
        }

        // Ender Bank currency belongs to the player, so the inventory does not require a block entity.
        this.enderCurrencyInventory = new EnderCurrencyInventory(playerInventory.player);
        this.player = playerInventory.player;
        this.container = new SimpleContainer(2);

        // Ender Bank Slots
        addSlot(new WalletSlot(container, 0, 26, 19)); // Wallet slot
        addSlot(new ValuableItemSlot(container, 1, 26, 56, enderCurrencyInventory, ItemStack.EMPTY, !playerInventory.player.level().isClientSide)); // Valuable item slot

        // Player Inventory Slots
        for (int row = 0; row < 3; ++row) {
            for (int col = 0; col < 9; ++col) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 89 + row * 18));
            }
        }

        // Player Hotbar Slots
        for (int col = 0; col < 9; ++col) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, 147));
        }
    }

    public EnderCurrencyInventory getEnderCurrencyInventory() {
        return enderCurrencyInventory;
    }

    public EnderBankBlockEntity getBlockEntity() {
        return blockEntity;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);

        // Only return the container contents on the server; on the client this would
        // add the mirrored container items to the client's inventory mirror.
        if (player.level().isClientSide) {
            return;
        }

        // Make sure the wallet carries its latest balance before it leaves the menu.
        ItemStack walletStack = container.getItem(0);
        if (walletStack.getItem() instanceof WalletItem) {
            ItemCurrencyInventory walletInventory = new ItemCurrencyInventory(walletCapacity, walletStack);
            walletStack.set(DataComponentRegistry.WALLET_CURRENCY.get(), walletInventory.getCurrency());
        }

        // Vanilla's clearContainer drops the items in the world when the player is dead or has
        // disconnected (their inventory is already saved or dropped by then), and otherwise
        // returns them to the inventory, dropping whatever doesn't fit.
        clearContainer(player, container);
    }









    @Override
    public void broadcastChanges() {
        super.broadcastChanges();

        if (player instanceof ServerPlayer serverPlayer) {
            long currency = enderCurrencyInventory.getCurrency();
            if (currency != lastSyncedCurrency) {
                EnderBankSyncPacket.sendToClient(serverPlayer, currency);
                lastSyncedCurrency = currency;
            }
        }
    }










    @Override
    public int getContainerSize() {
        return 2; // 2 slots in the ender bank (wallet + valuable item)
    }

    @Override
    public boolean stillValid(Player player) {
        if (blockEntity == null || player.isRemoved()) {
            return false;
        }
        BlockPos pos = blockEntity.getBlockPos();
        return player.level().getBlockEntity(pos) == blockEntity
                && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
    }
}
