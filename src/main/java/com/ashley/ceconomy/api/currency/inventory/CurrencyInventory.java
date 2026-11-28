package com.ashley.ceconomy.api.currency.inventory;

import com.ashley.ceconomy.main.CEconomyMain;

public abstract class CurrencyInventory {

    private final long currencyCapacity;

    public CurrencyInventory(long currencyCapacity) {
        this.currencyCapacity = currencyCapacity;
    }

    public abstract long getCurrency();
    public abstract void setCurrency(long amount);

    public long getCurrencyCapacity() {
        return currencyCapacity;
    }

    public boolean canDepositCurrency(long amount) {
        long current = getCurrency();
        return amount >= 0 && current >= 0 && amount <= currencyCapacity - current;
    }

    public void depositCurrency(long amount) {
        if (amount <= 0) {
            if (CEconomyMain.isDebugMode()) {
                System.out.println("Attempted to deposit a negative currency amount: " + amount);
            }
            return;
        }
        if (canDepositCurrency(amount)) {
            setCurrency(getCurrency() + amount);
        }
    }


    public boolean canWithdrawCurrency(long amount) {
        return amount >= 0 && getCurrency() >= amount;
    }

    public void withdrawCurrency(long amount) {
        if (amount <= 0) {
            if (CEconomyMain.isDebugMode()) {
                System.out.println("Attempted to withdraw a negative currency amount: " + amount);
            }
            return;
        }
        if (canWithdrawCurrency(amount)) {
            setCurrency(getCurrency() - amount);
        }
    }

    public boolean tryWithdrawCurrency(long amount) {

        if (canWithdrawCurrency(amount)) {
            withdrawCurrency(amount);
            return true;
        }

        return false;
    }
}
