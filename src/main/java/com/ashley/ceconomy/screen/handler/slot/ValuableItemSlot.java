package com.ashley.ceconomy.screen.handler.slot;

import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.api.currency.inventory.ICurrencyInventoryItem;
import com.ashley.ceconomy.api.currency.inventory.ItemCurrencyInventory;
import com.ashley.ceconomy.api.item.IPlaceInCurrencyContainer;
import com.ashley.ceconomy.item.WalletItem;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import com.ashley.ceconomy.api.item.ValuableItem;
import com.ashley.ceconomy.api.item.ValuableItemHelper;
import com.ashley.ceconomy.api.currency.inventory.CurrencyInventory;

public class ValuableItemSlot extends Slot {


    private final CurrencyInventory currencyInventory;
    private final ItemStack openWalletStack;
    private final boolean processDeposits;

    public ValuableItemSlot(Container container, int index, int x, int y, CurrencyInventory currencyInventory, ItemStack openWalletStack) {
        this(container, index, x, y, currencyInventory, openWalletStack, true);
    }

    public ValuableItemSlot(Container container, int index, int x, int y, CurrencyInventory currencyInventory,
                            ItemStack openWalletStack, boolean processDeposits) {
        super(container, index, x, y);
        this.currencyInventory = currencyInventory;
        this.openWalletStack = openWalletStack;
        this.processDeposits = processDeposits;
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        // Prevent inserting the currently open wallet into the slot
        if (stack.getItem() instanceof WalletItem && stack == openWalletStack) {
            return false;
        }

        // Allow inserting other wallets
        if (stack.getItem() instanceof WalletItem) {
            return true;
        }

        // Check if the stack is a valuable item
        ValuableItem valuableItem = ValuableItemHelper.getItemValue(stack.getItem());
        if (valuableItem != null && valuableItem.getValue() > 0) {
            return true;
        }

        // Check if the item implements IPlaceInCurrencyContainer and is valid
        if (stack.getItem() instanceof IPlaceInCurrencyContainer containerItem) {
            return containerItem.consumeInCurrencyContainer(stack);
        }

        return false;
    }


    @Override
    public void set(ItemStack stack) {
        super.set(stack);

        if (processDeposits && !stack.isEmpty()) {
            // A second wallet is a temporary transfer source, never nested or consumed.
            if (stack.getItem() instanceof WalletItem walletItem) {
                if (stack != openWalletStack) {
                    CurrencyHelper.transferOrFillCurrency(walletItem.getCurrencyInventory(stack), currencyInventory, Long.MAX_VALUE);
                }
                this.container.setChanged();
                return;
            }

            // Handle valuable items
            ValuableItem valuableItem = ValuableItemHelper.getItemValue(stack.getItem());
            if (valuableItem != null && valuableItem.getValue() > 0) {
                long coinValue = valuableItem.getValue();
                long capacityLeft = currencyInventory.getCurrencyCapacity() - currencyInventory.getCurrency();

                int itemsToDeposit = (int) Math.min(Math.max(0, capacityLeft) / coinValue, stack.getCount());
                currencyInventory.depositCurrency(itemsToDeposit * coinValue);

                stack.shrink(itemsToDeposit);
            }

            // Handle checks
            if (stack.getItem() instanceof ICurrencyInventoryItem currencyItem) {
                ItemCurrencyInventory itemCurrencyInventory = currencyItem.getCurrencyInventory(stack);

                if (itemCurrencyInventory != null) {
                    long checkCurrency = itemCurrencyInventory.getCurrency();
                    long capacityLeft = currencyInventory.getCurrencyCapacity() - currencyInventory.getCurrency();

                    // Determine how much currency can be deposited
                    long amountToDeposit = Math.min(checkCurrency, capacityLeft);

                    if (amountToDeposit > 0) {
                        // Deposit currency into the main inventory
                        currencyInventory.depositCurrency(amountToDeposit);

                        // Remove currency from the item's inventory
                        itemCurrencyInventory.withdrawCurrency(amountToDeposit);

                        // If the item's currency inventory is empty, shrink the stack
                        if (itemCurrencyInventory.getCurrency() == 0) {
                            stack.shrink(1);
                        }
                    }
                }
            }
        }

        this.container.setChanged();
    }

}
