package com.ashley.ceconomy.api.screen.handler;

import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.api.currency.inventory.CurrencyInventory;
import com.ashley.ceconomy.api.currency.inventory.ICurrencyInventoryItem;
import com.ashley.ceconomy.api.currency.inventory.ItemCurrencyInventory;
import com.ashley.ceconomy.api.item.IPlaceInCurrencyContainer;
import com.ashley.ceconomy.api.item.ValuableItem;
import com.ashley.ceconomy.api.item.ValuableItemHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

public class ScreenHandlerHelper {

    public static void handleDepositCurrencySlot(Container inventory, int slotIndex, CurrencyInventory currencyInventory) {

        // Get the item stack in the specified slot
        ItemStack stackInSlot = inventory.getItem(slotIndex);
        ValuableItem valuableItem = ValuableItemHelper.getItemValue(stackInSlot.getItem());

        // If the item stack is a valuable item
        if (valuableItem != null && valuableItem.getValue() > 0) {
            long amountToAdd = 0;
            int stacksToRemove = 0;

            // Calculate the total value that can be added and how many items to remove
            for (int i = 0; i < stackInSlot.getCount(); i++) {
                if (currencyInventory.canDepositCurrency(valuableItem.getValue() + amountToAdd)) {
                    amountToAdd += valuableItem.getValue();
                    stacksToRemove++;
                } else {
                    break;
                }
            }

            // Deposit the currency and update the stack
            currencyInventory.depositCurrency(amountToAdd);
            stackInSlot.shrink(stacksToRemove);
            inventory.setChanged();
        }

        // If the item stack is a currency inventory item and can be placed in a currency container
        else if (stackInSlot.getItem() instanceof ICurrencyInventoryItem slotCurrencyItem
                && stackInSlot.getItem() instanceof IPlaceInCurrencyContainer placeInCurrencyContainer) {

            // Get the currency inventory for the stack
            ItemCurrencyInventory slotCurrencyInv = slotCurrencyItem.getCurrencyInventory(stackInSlot);

            long currencyInSlot = slotCurrencyInv.getCurrency();
            long space = currencyInventory.getCurrencyCapacity() - currencyInventory.getCurrency();

            // Consume the currency in the container if possible
            if (placeInCurrencyContainer.consumeInCurrencyContainer(stackInSlot)) {
                if (CurrencyHelper.tryTransferCurrency(slotCurrencyInv, currencyInventory, currencyInSlot)) {
                    stackInSlot.shrink(1);
                }
            }
            // Otherwise, transfer as much currency as possible
            else {
                CurrencyHelper.tryTransferCurrency(slotCurrencyInv, currencyInventory, Math.min(currencyInSlot, space));
            }

            inventory.setChanged();
        }
    }
}
