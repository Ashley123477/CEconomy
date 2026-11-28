package com.ashley.ceconomy.api.trade;

import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.api.currency.inventory.ICurrencyInventoryBlock;
import com.ashley.ceconomy.api.currency.network.CurrencyNetworkHelper;
import com.ashley.ceconomy.api.security.*;
import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.ceconomy.event.ItemTradeEvent;
import com.ashley.ceconomy.item.WalletItem;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.registry.SoundEventRegistry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import java.util.*;

/** Plans ordinary set trades before changing any items, balances or dynamic prices. */
public final class OrdinaryTradeService {
    private static final String ERROR = "error.ceconomy.trading_post.";
    private OrdinaryTradeService() {}

    /** Null means success; otherwise returns an existing translated rejection reason. */
    public static String trade(TradingPostBlockEntity post, Player player, int amount) {
        return trade(post, player, amount, null);
    }

    /** Terms the player was shown; the trade is refused if the post no longer matches them. */
    public record ExpectedTerms(long price, int amount, boolean buyMode, net.minecraft.world.item.ItemStack item) {
        public static ExpectedTerms of(TradingPostBlockEntity post, int sets) {
            return new ExpectedTerms(post.getBulkTradePrice(sets), sets * post.getTradeAmount(), post.isBuyMode(),
                    post.getTradeStack().copy());
        }
    }

    public static String trade(TradingPostBlockEntity post, Player player, int amount, ExpectedTerms expected) {
        if (!(post.getLevel() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || player.level() != level || post.isRemoved() || level.getBlockEntity(post.getBlockPos()) != post
                || player.isRemoved() || !player.isAlive() || player.isSpectator()
                || player.distanceToSqr(post.getBlockPos().getCenter()) > 64)
            return ERROR + "invalid_trade";
        if (!SecurityHelper.canAccess(player, post, SecurityAction.USE)) return "error.ceconomy.security.cant_access";
        if (post.getMatchBinding() != null) return ERROR + "quote_required";
        if (!post.isTradeValid() || amount <= 0 || amount % post.getTradeAmount() != 0) return ERROR + "invalid_trade";
        long price;
        try { price = post.getBulkTradePrice(amount / post.getTradeAmount()); }
        catch (IllegalArgumentException | ArithmeticException error) { return ERROR + "invalid_trade"; }
        if (price < 0) return ERROR + "invalid_trade";
        if (expected != null && (expected.price() != price || expected.amount() != amount || expected.buyMode() != post.isBuyMode()
                || !net.minecraft.world.item.ItemStack.isSameItemSameComponents(expected.item(), post.getTradeStack()))) {
            post.sync(); // Push the current terms so the player sees what changed.
            return ERROR + "terms_changed";
        }
        var wallet = CurrencyHelper.getCurrentWallet(player);
        if (!(wallet.getItem() instanceof WalletItem walletItem)) return ERROR + "no_wallet";
        var walletCurrency = walletItem.getCurrencyInventory(wallet);
        var sources = TradeQuoteService.snapshot(player.getInventory());
        var stock = TradeQuoteService.snapshot(post);
        var sourcesAfter = copy(sources);
        var stockAfter = copy(stock);
        var configuration = TradeQuoteService.configuration(post);
        boolean buying = post.isBuyMode();
        var template = post.getTradeStack().copyWithCount(1);
        if (buying) {
            int remaining = amount;
            for (int slot = 0; slot < sourcesAfter.size() && remaining > 0; slot++) {
                var stack = sourcesAfter.get(slot);
                if (TradeQuoteService.isArmorSlot(slot) || player.getInventory().getItem(slot) == wallet
                        || !ItemStack.isSameItemSameComponents(stack, template)) continue;
                int count = Math.min(remaining, stack.getCount());
                stack.shrink(count); remaining -= count;
            }
            if (remaining > 0) return ERROR + "no_items_player";
            if (!post.isAdminMode() && !insert(stockAfter, template, amount, stockAfter.size()))
                return ERROR + "cant_fit_items_trading_post";
        } else {
            if (!post.isAdminMode() && !consume(stockAfter, template, amount)) return ERROR + "no_items_trading_post";
            if (!insert(sourcesAfter, template, amount, 36)) return ERROR + "cant_fit_items_player";
        }
        long delta = buying ? price : -price;
        if (!TradeTransaction.canChange(walletCurrency, delta)) return ERROR + (buying ? "cant_fit_funds_player" : "no_funds_player");
        ICurrencyInventoryBlock bank = post.isAdminMode() || price == 0 ? null : buying
                ? CurrencyNetworkHelper.getConnectedBankWithMostCurrency(post.getLocation())
                : CurrencyNetworkHelper.getConnectedBankWithLeastCurrency(post.getLocation());
        var bankCurrency = bank == null ? null : bank.getCurrencyInventory();
        if (!post.isAdminMode() && price > 0 && (bankCurrency == null || !TradeTransaction.canChange(bankCurrency, -delta)))
            return ERROR + (buying ? "no_funds_trading_post" : "cant_fit_funds_trading_post");
        if (!configuration.equals(TradeQuoteService.configuration(post)) || buying != post.isBuyMode()
                || !SecurityHelper.canAccess(player, post, SecurityAction.USE)) return ERROR + "invalid_trade";
        if (!TradeTransaction.commit(player, post, wallet, walletCurrency, bankCurrency, sources, sourcesAfter,
                stock, stockAfter, walletCurrency.getCurrency(), bankCurrency == null ? 0 : bankCurrency.getCurrency(), delta))
            return ERROR + "invalid_trade";
        post.onSuccessfulTrade(amount);
        try {
            NeoForge.EVENT_BUS.post(buying ? new ItemTradeEvent.Sell(player, template, amount)
                    : new ItemTradeEvent.Buy(player, template, amount));
        } catch (RuntimeException error) { CEconomyMain.LOGGER.error("Ordinary trade notification failed after commit", error); }
        level.playSound(null, player.getOnPos(), SoundEventRegistry.COIN.get(), SoundSource.PLAYERS, 0.1F, 1.0F);
        return null;
    }

    private static List<ItemStack> copy(List<ItemStack> items) {
        return items.stream().map(ItemStack::copy).collect(java.util.stream.Collectors.toCollection(ArrayList::new));
    }
    private static boolean consume(List<ItemStack> items, ItemStack template, int count) {
        for (var stack : items) {
            if (!ItemStack.isSameItemSameComponents(stack, template)) continue;
            int removed = Math.min(count, stack.getCount()); stack.shrink(removed); count -= removed;
            if (count == 0) return true;
        }
        return false;
    }
    private static boolean insert(List<ItemStack> items, ItemStack template, int count, int slots) {
        for (int pass = 0; pass < 2; pass++) for (int slot = 0; slot < slots && count > 0; slot++) {
            var stack = items.get(slot);
            if (pass == 0 && !stack.isEmpty() && ItemStack.isSameItemSameComponents(stack, template)) {
                int added = Math.min(count, Math.max(0, stack.getMaxStackSize() - stack.getCount()));
                stack.grow(added); count -= added;
            } else if (pass == 1 && stack.isEmpty()) {
                int added = Math.min(count, template.getMaxStackSize());
                items.set(slot, template.copyWithCount(added)); count -= added;
            }
        }
        return count == 0;
    }
}
