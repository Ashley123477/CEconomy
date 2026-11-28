package com.ashley.ceconomy.api.currency.inventory;

import com.ashley.ceconomy.config.CEconomyConfig;
import com.ashley.ceconomy.main.CEconomyMain;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

public class EnderCurrencyInventory extends CurrencyInventory {

    private final Player player;

    public EnderCurrencyInventory(Player player) {
        super(CEconomyConfig.COMMON.enderBankCurrencyCapacity.get());
        this.player = player;
    }

    @Override
    public long getCurrency() {
        CompoundTag playerData = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        return playerData.contains("EnderBankCurrency") ? playerData.getLong("EnderBankCurrency") : 0;
    }

    @Override
    public void setCurrency(long amount) {
        long cappedAmount = Math.max(0, Math.min(amount, getCurrencyCapacity()));
        CompoundTag playerData = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);

        if (playerData.getLong("EnderBankCurrency") != cappedAmount) {
            playerData.putLong("EnderBankCurrency", cappedAmount);
            player.getPersistentData().put(Player.PERSISTED_NBT_TAG, playerData);
            if (CEconomyMain.isDebugMode()) {
                System.out.println("[EnderBank] Persistent data updated: " + cappedAmount);
            }
        }
    }




    // No return value for depositCurrency and withdrawCurrency
    @Override
    public void depositCurrency(long amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Cannot deposit negative amounts");
        }
        if (canDepositCurrency(amount)) {
            setCurrency(getCurrency() + amount);
        }
    }

    @Override
    public void withdrawCurrency(long amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Cannot withdraw negative amounts");
        }
        if (canWithdrawCurrency(amount)) {
            setCurrency(getCurrency() - amount);
        }
    }
}
