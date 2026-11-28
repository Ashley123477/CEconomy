package com.ashley.ceconomy.screen.handler;

import com.ashley.ceconomy.api.currency.inventory.BlockCurrencyInventory;
import com.ashley.ceconomy.api.screen.handler.BaseScreenHandler;
import com.ashley.ceconomy.block.entity.BankBlockEntity;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.registry.ScreenHandlerTypeRegistry;
import com.ashley.ceconomy.screen.handler.slot.ValuableItemSlot;
import com.ashley.ceconomy.screen.handler.slot.WalletSlot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

public class BankScreenHandler extends BaseScreenHandler {

    private BankBlockEntity bank;
    private final ContainerLevelAccess access;

    public static final int BANK_BLOCK_ITEM_SLOT = 2;

    public BankScreenHandler(int syncId, Inventory playerInventory, FriendlyByteBuf data) {
        super(ScreenHandlerTypeRegistry.BANK.get(), syncId);
        this.access = ContainerLevelAccess.NULL;

        // Resolve the block entity defensively: on the client the block may already be
        // gone or of the wrong type when the open-screen packet is processed.
        BlockPos pos = data.readBlockPos();
        BlockEntity blockEntity = playerInventory.player.getCommandSenderWorld().getBlockEntity(pos);
        if (blockEntity instanceof BankBlockEntity bankEntity) {
            this.bank = bankEntity;
        } else {
            CEconomyMain.LOGGER.warn("BankScreenHandler: Block entity at " + pos + " is not a BankBlockEntity ("
                    + (blockEntity == null ? "null" : blockEntity.getClass().getSimpleName())
                    + "); opening menu with a null block entity");
            this.bank = null;
        }

        if (bank != null) {
            // Use ItemHandlerContainerWrapper for the inventory
            Container containerWrapper = new ItemHandlerContainerWrapper(bank.inventory);
            addSlot(new WalletSlot(containerWrapper, 0, 26, 19));
            addSlot(new ValuableItemSlot(containerWrapper, 1, 26, 56, bank.getCurrencyInventory(), ItemStack.EMPTY, !playerInventory.player.level().isClientSide));
        } else {
            // Fallback so the menu keeps a consistent slot layout without a block entity.
            // The menu auto-closes immediately (stillValid returns false), so these slots are inert.
            Container emptyContainer = new SimpleContainer(2);
            addSlot(new WalletSlot(emptyContainer, 0, 26, 19));
            addSlot(new ValuableItemSlot(emptyContainer, 1, 26, 56, new BlockCurrencyInventory(0), ItemStack.EMPTY, !playerInventory.player.level().isClientSide));
        }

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

    public BankScreenHandler(int syncId, Inventory playerInventory, BankBlockEntity bankEntity) {
        this(syncId, playerInventory, bankEntity, ContainerLevelAccess.NULL);
    }

    public BankScreenHandler(int syncId, Inventory playerInventory, BankBlockEntity bankEntity, ContainerLevelAccess access) {
        super(ScreenHandlerTypeRegistry.BANK.get(), syncId);
        this.bank = bankEntity;
        this.access = access;

        // Use ItemHandlerContainerWrapper for the inventory
        Container containerWrapper = new ItemHandlerContainerWrapper(bankEntity.inventory);

        // Bank Inventory Slots
        addSlot(new WalletSlot(containerWrapper, 0, 26, 19));

        addSlot(new ValuableItemSlot(containerWrapper, 1, 26, 56, bank.getCurrencyInventory(), ItemStack.EMPTY, !playerInventory.player.level().isClientSide));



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

    @Override
    public boolean stillValid(Player player) {
        if (bank == null) {
            return false;
        }
        if (!player.level().isClientSide && (!bank.canPlayerAccess(player)
                || player.level().getBlockEntity(bank.getBlockPos()) != bank
                || player.distanceToSqr(bank.getBlockPos().getCenter()) > 64.0)) return false;
        return access.evaluate((level, pos) -> {
            BlockEntity entity = level.getBlockEntity(pos);
            boolean isValid = entity == bank;
            if (CEconomyMain.isDebugMode()) {
                System.out.println("stillValid: BlockEntity at " + pos + " is " + entity + ", expected " + bank + ". Result: " + isValid);
            }
            return isValid;
        }, true);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        // Nothing to move when the block entity is missing; keeps the fallback
        // slots inert instead of losing items into a dead menu.
        if (bank == null) {
            return ItemStack.EMPTY;
        }
        ItemStack originalStack = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);

        if (slot != null && slot.hasItem()) {
            ItemStack stackInSlot = slot.getItem();
            originalStack = stackInSlot.copy();

            // If the slot is in the bank inventory
            if (index < 2) {
                // Move the item to the player's inventory
                if (!this.moveItemStackTo(stackInSlot, 2, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                // Move the item to the bank inventory
                if (!this.moveItemStackTo(stackInSlot, 0, 2, false)) {
                    return ItemStack.EMPTY;
                }
            }

            if (stackInSlot.isEmpty()) {
                slot.set(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }

        return originalStack;
    }

    @Override
    public int getContainerSize() {
        return 2; // Number of slots in the bank inventory (wallet + valuable item)
    }


    public BankBlockEntity getBank() {
        return bank;
    }
}
