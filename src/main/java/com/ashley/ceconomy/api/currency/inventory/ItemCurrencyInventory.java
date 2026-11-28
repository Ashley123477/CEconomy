package com.ashley.ceconomy.api.currency.inventory;

import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.registry.DataComponentRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

public class ItemCurrencyInventory extends CurrencyInventory {

    private final ItemStack stack;

    // Constructor
    public ItemCurrencyInventory(long capacity, ItemStack stack) {
        super(capacity);
        this.stack = stack;
    }

    @Override
    public long getCurrency() {
        return stack.getOrDefault(DataComponentRegistry.WALLET_CURRENCY, 0L);
    }


    @Override
    public void setCurrency(long amount) {
        // Deposits enforce capacity before writing. Preserve the remainder of an
        // over-capacity balance on withdrawal and allow exact transaction rollback.
        long cappedAmount = Math.max(0, amount);

        // ✅ Only update if value changed
        long currentAmount = stack.getOrDefault(DataComponentRegistry.WALLET_CURRENCY.get(), 0L);
        if (currentAmount != cappedAmount) {
            stack.set(DataComponentRegistry.WALLET_CURRENCY.get(), cappedAmount);

            if (CEconomyMain.isDebugMode()) {
                System.out.println("WalletItem: Persistently stored currency -> " + cappedAmount);
            }
        }
    }



    public boolean canDepositCurrency(long amount) {
        long currentCurrency = getCurrency();
        long capacity = getCurrencyCapacity();
        return amount >= 0 && currentCurrency >= 0 && amount <= capacity - currentCurrency;
    }
}
