package com.ashley.ceconomy.screen.handler.slot;

import com.ashley.ceconomy.item.WalletItem;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class WalletSlot extends Slot {

    public WalletSlot(Container container, int index, int x, int y) {
        super(container, index, x, y);
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        // Only allow wallet items in the wallet slot
        return stack.getItem() instanceof WalletItem;
    }
}
