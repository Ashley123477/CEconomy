package com.ashley.ceconomy.screen.handler;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

public class ItemHandlerContainerWrapper implements Container {
    private final IItemHandler itemHandler;

    public ItemHandlerContainerWrapper(IItemHandler itemHandler) {
        this.itemHandler = itemHandler;
    }

    @Override
    public int getContainerSize() {
        return itemHandler.getSlots();
    }

    @Override
    public ItemStack getItem(int slot) {
        return itemHandler.getStackInSlot(slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (!itemHandler.getStackInSlot(slot).isEmpty()) {
            itemHandler.extractItem(slot, itemHandler.getStackInSlot(slot).getCount(), false);
        }
        itemHandler.insertItem(slot, stack, false);
        setChanged();
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack extracted = itemHandler.extractItem(slot, amount, false);
        setChanged();
        return extracted;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack stack = itemHandler.getStackInSlot(slot);
        if (!stack.isEmpty()) {
            itemHandler.extractItem(slot, stack.getCount(), false);
            setChanged();
        }
        return stack;
    }

    @Override
    public void clearContent() {
        for (int i = 0; i < itemHandler.getSlots(); i++) {
            itemHandler.extractItem(i, Integer.MAX_VALUE, false);
        }
        setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public boolean isEmpty() {
        for (int i = 0; i < itemHandler.getSlots(); i++) {
            if (!itemHandler.getStackInSlot(i).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void setChanged() {
        // Notify that the container's state has changed.
        // If you need custom behavior here, you can add it.
    }
}
