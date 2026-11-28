package com.ashley.ceconomy.api.currency.inventory;

import com.ashley.ceconomy.main.CEconomyMain;

public class BlockCurrencyInventory extends CurrencyInventory {

    private long currency = 0;
    private final Runnable onChanged;

    public BlockCurrencyInventory(long capacity) {
        this(capacity, () -> { });
    }

    public BlockCurrencyInventory(long capacity, Runnable onChanged) {
        super(capacity);
        this.onChanged = onChanged;
    }

    @Override
    public long getCurrency() {
        return currency;
    }

    @Override
    public void setCurrency(long amount) {
        long cappedAmount = Math.max(0, Math.min(amount, getCurrencyCapacity()));
        if (CEconomyMain.isDebugMode()) {
            System.out.println("[BankDebug] Setting Bank Currency: Current = " + this.currency + ", New = " + cappedAmount);
        }
        if (currency != cappedAmount) {
            currency = cappedAmount;
            onChanged.run();
        }
    }

    public void loadCurrency(long amount) {
        currency = Math.max(0, Math.min(amount, getCurrencyCapacity()));
    }
}
