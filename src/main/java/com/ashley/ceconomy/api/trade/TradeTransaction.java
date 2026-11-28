package com.ashley.ceconomy.api.trade;

import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.api.currency.inventory.CurrencyInventory;
import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.registry.DataComponentRegistry;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import java.util.List;

/** Shared exact item/currency commit boundary for ordinary and matching trades. */
final class TradeTransaction {
    private TradeTransaction() {}

    static boolean canChange(CurrencyInventory inventory, long delta) {
        return delta != Long.MIN_VALUE && inventory.getCurrency() >= 0 && (delta == 0 || (delta > 0
                ? inventory.canDepositCurrency(delta) : inventory.canWithdrawCurrency(-delta)));
    }

    static boolean commit(Player player, TradingPostBlockEntity post, ItemStack wallet,
                          CurrencyInventory walletCurrency, CurrencyInventory bankCurrency,
                          List<ItemStack> sources, List<ItemStack> sourcesAfter,
                          List<ItemStack> stock, List<ItemStack> stockAfter,
                          long walletBefore, long bankBefore, long delta) {
        if (!TradeQuoteService.unchanged(player.getInventory(), sources)
                || !TradeQuoteService.unchanged(post, stock)
                || CurrencyHelper.getCurrentWallet(player) != wallet
                || walletCurrency.getCurrency() != walletBefore || !canChange(walletCurrency, delta)
                || bankCurrency != null && (bankCurrency.getCurrency() != bankBefore || !canChange(bankCurrency, -delta)))
            return false;
        int walletSlot = -1;
        for (int slot = 0; slot < sources.size(); slot++) if (player.getInventory().getItem(slot) == wallet) {
            if (!ItemStack.matches(sources.get(slot), sourcesAfter.get(slot))) return false;
            walletSlot = slot;
        }
        boolean walletHadCurrency = wallet.has(DataComponentRegistry.WALLET_CURRENCY.get());
        long walletAfter = Math.addExact(walletBefore, delta);
        long bankAfter = bankCurrency == null ? 0 : Math.subtractExact(bankBefore, delta);
        try {
            apply(player.getInventory(), sourcesAfter);
            apply(post, stockAfter);
            change(walletCurrency, delta);
            if (bankCurrency != null) change(bankCurrency, -delta);
            if (walletSlot >= 0 && player.getInventory().getItem(walletSlot) != wallet || walletCurrency.getCurrency() != walletAfter
                    || bankCurrency != null && bankCurrency.getCurrency() != bankAfter
                    || !matches(player.getInventory(), sourcesAfter, wallet)
                    || !TradeQuoteService.unchanged(post, stockAfter))
                throw new IllegalStateException("Trade did not commit exactly");
            return true;
        } catch (RuntimeException error) {
            // Keep the payment wallet's live reference on rollback.
            try {
                if (walletSlot >= 0 && player.getInventory().getItem(walletSlot) != wallet)
                    player.getInventory().setItem(walletSlot, wallet);
                restore(player.getInventory(), sources, wallet);
            }
            catch (RuntimeException restoreError) { error.addSuppressed(restoreError); }
            try { apply(post, stock); }
            catch (RuntimeException restoreError) { error.addSuppressed(restoreError); }
            try {
                walletCurrency.setCurrency(walletBefore);
                if (!walletHadCurrency) wallet.remove(DataComponentRegistry.WALLET_CURRENCY.get());
            }
            catch (RuntimeException restoreError) { error.addSuppressed(restoreError); }
            try { if (bankCurrency != null) bankCurrency.setCurrency(bankBefore); }
            catch (RuntimeException restoreError) { error.addSuppressed(restoreError); }
            CEconomyMain.LOGGER.error("Trade transaction rolled back", error);
            return false;
        }
    }

    private static void change(CurrencyInventory inventory, long delta) {
        if (delta > 0) inventory.depositCurrency(delta);
        else if (delta < 0) inventory.withdrawCurrency(-delta);
    }

    private static void apply(Container container, List<ItemStack> planned) {
        for (int slot = 0; slot < planned.size(); slot++)
            if (!ItemStack.matches(container.getItem(slot), planned.get(slot)))
                container.setItem(slot, planned.get(slot).copy());
        container.setChanged();
    }

    private static void restore(Container container, List<ItemStack> before, ItemStack wallet) {
        for (int slot = 0; slot < before.size(); slot++)
            if (container.getItem(slot) != wallet && !ItemStack.matches(container.getItem(slot), before.get(slot)))
                container.setItem(slot, before.get(slot).copy());
        container.setChanged();
    }

    private static boolean matches(Container container, List<ItemStack> expected, ItemStack wallet) {
        for (int slot = 0; slot < expected.size(); slot++)
            if (container.getItem(slot) != wallet && !ItemStack.matches(container.getItem(slot), expected.get(slot))) return false;
        return true;
    }
}
