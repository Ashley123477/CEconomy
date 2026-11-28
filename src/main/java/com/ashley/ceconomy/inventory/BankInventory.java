package com.ashley.ceconomy.inventory;

import com.ashley.ceconomy.api.item.ValuableItemHelper;
import com.ashley.ceconomy.api.item.IPlaceInCurrencyContainer;
import com.ashley.ceconomy.api.item.ValuableItem;
import com.ashley.ceconomy.block.entity.BankBlockEntity;
import com.ashley.ceconomy.item.WalletItem;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public interface BankInventory {

    /**
     * Determines if an item can be inserted into a specific slot.
     *
     * @param slot  The slot index.
     * @param stack The item stack to insert.
     * @param side  The side of the block being interacted with (nullable).
     * @return True if the item can be inserted; false otherwise.
     */
    default boolean canInsert(int slot, ItemStack stack, @Nullable Direction side) {

        if (slot == BankBlockEntity.WALLET_SLOT) {
            return stack.getItem() instanceof WalletItem;
        }

        if (slot == BankBlockEntity.VALUABLE_ITEM_SLOT) {
            ValuableItem value = ValuableItemHelper.getItemValue(stack.getItem());
            return (value != null && value.getValue() > 0) || stack.getItem() instanceof IPlaceInCurrencyContainer;
        }

        return true;
    }
}
