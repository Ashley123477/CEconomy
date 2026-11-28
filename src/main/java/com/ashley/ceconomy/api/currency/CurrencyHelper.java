package com.ashley.ceconomy.api.currency;

import com.ashley.ceconomy.api.currency.inventory.CurrencyInventory;
import com.ashley.ceconomy.compat.CuriosCompat;
import com.ashley.ceconomy.item.WalletItem;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.screen.handler.EnderBankScreenHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.text.DecimalFormat;
import java.util.List;

public class CurrencyHelper {

    public static boolean tryTransferCurrency(CurrencyInventory sourceInv, CurrencyInventory targetInv, long amount) {
        if (sourceInv.canWithdrawCurrency(amount) && targetInv.canDepositCurrency(amount)) {
            sourceInv.withdrawCurrency(amount);
            targetInv.depositCurrency(amount);
            return true;
        }
        return false;
    }

    public static boolean canTransferCurrency(CurrencyInventory sourceInv, CurrencyInventory targetInv, long amount) {
        return sourceInv.canWithdrawCurrency(amount) && targetInv.canDepositCurrency(amount);
    }

    public static void transferOrFillCurrency(CurrencyInventory sourceInv, CurrencyInventory targetInv, long amount) {
        if (amount <= 0 || sourceInv == targetInv) return;
        if (sourceInv.getCurrency() < 0 || targetInv.getCurrency() < 0
                || targetInv.getCurrency() > targetInv.getCurrencyCapacity()) return;
        // Cap the transfer before changing either balance.
        long transferableAmount = Math.min(amount, sourceInv.getCurrency()); // Max amount source can provide
        transferableAmount = Math.min(transferableAmount, targetInv.getCurrencyCapacity() - targetInv.getCurrency()); // Max target can accept

        if (transferableAmount > 0) {
            sourceInv.withdrawCurrency(transferableAmount);
            targetInv.depositCurrency(transferableAmount);
        }
    }




    public static ItemStack getCurrentWallet(Player player) {
        // Main hand
        if (player.getMainHandItem().getItem() instanceof WalletItem) {
            return player.getMainHandItem();
        }

        // Offhand
        if (player.getOffhandItem().getItem() instanceof WalletItem) {
            return player.getOffhandItem();
        }

        // Inventory
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.getItem() instanceof WalletItem) {
                return stack;
            }
        }

        if (player.containerMenu instanceof EnderBankScreenHandler handler) {
            ItemStack walletStack = handler.getWalletStack(); // Assuming this retrieves the slot's ItemStack
            if (!walletStack.isEmpty() && walletStack.getItem() instanceof WalletItem) {
                return walletStack;
            }
        }

        // Curios API
        if (CEconomyMain.curiosLoaded()) {
            return CuriosCompat.getWalletFromCurios(player);
        }

        return ItemStack.EMPTY;
    }

    public static MutableComponent formatCurrency(long amount, boolean showFullNumber) {
        if (!showFullNumber) {
            if (amount > 999_999_999_999_999L) {
                return Component.literal(insertCommasLong(amount / 1_000_000_000_000_000D, true))
                        .append(Component.literal("Q").setStyle(Style.EMPTY))
                        .append(Component.translatable("text.ceconomy.currency_name"));
            }

            if (amount > 999_999_999_999L) {
                return Component.literal(insertCommasLong(amount / 1_000_000_000_000D, true))
                        .append(Component.literal("T").setStyle(Style.EMPTY))
                        .append(Component.translatable("text.ceconomy.currency_name"));
            }

            if (amount > 999_999_999) {
                return Component.literal(insertCommasLong(amount / 1_000_000_000D, true))
                        .append(Component.literal("B").setStyle(Style.EMPTY))
                        .append(Component.translatable("text.ceconomy.currency_name"));
            }

            if (amount > 999_999) {
                return Component.literal(insertCommasLong(amount / 1_000_000D, true))
                        .append(Component.literal("M").setStyle(Style.EMPTY))
                        .append(Component.translatable("text.ceconomy.currency_name"));
            }
        }

        return Component.literal(new DecimalFormat("#,###").format(amount)).append(Component.translatable("text.ceconomy.currency_name"));
    }

    public static String insertCommasLong(double amount, boolean showDecimals) {
        DecimalFormat formatter = new DecimalFormat(showDecimals ? "#,###.00" : "#,###");
        return formatter.format(amount);
    }

    public static void addCurrencyLore(List<Component> tooltip, String key, long currentCurrency) {
        addCurrencyLore(tooltip, key, currentCurrency, 0);
    }

    public static void addCurrencyLore(List<Component> tooltip, String key, long currentCurrency, long currencyCapacity) {
        MutableComponent amount = formatCurrency(currentCurrency, false).setStyle(Style.EMPTY.withColor(ChatFormatting.GOLD));

        if (currencyCapacity > 0) {
            amount.append(Component.literal(" / ").setStyle(Style.EMPTY))
                    .append(formatCurrency(currencyCapacity, false).setStyle(Style.EMPTY.withColor(ChatFormatting.GOLD)));
        }

        tooltip.add(Component.translatable("text.ceconomy." + key)
                .setStyle(Style.EMPTY.withColor(ChatFormatting.GRAY))
                .append(Component.literal(": ").setStyle(Style.EMPTY))
                .append(amount));
    }

    public static long readFromNBT(CompoundTag nbt) {
        return nbt.contains("Currency") ? nbt.getLong("Currency") : 0; // Default to 0 if key is absent
    }

    public static void writeToNBT(CompoundTag nbt, long amount) {
        nbt.putLong("Currency", amount); // Directly write the currency value
    }
}
