package com.ashley.ceconomy.api.trade;

import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.api.currency.inventory.BlockCurrencyInventory;
import com.ashley.ceconomy.block.entity.*;
import com.ashley.ceconomy.config.CEconomyConfig;
import com.ashley.ceconomy.item.WalletItem;
import com.ashley.ceconomy.registry.*;
import com.ashley.ceconomy.trades.TradeRow;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.*;

@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid="ceconomy", bus=EventBusSubscriber.Bus.MOD)
public final class TradeTransactionGameTests {
    @SubscribeEvent public static void register(RegisterGameTestsEvent event) {
        if (!Boolean.getBoolean("ceconomy.tradeTests")) return;
        for (var method : TradeTransactionGameTests.class.getDeclaredMethods())
            if (method.isAnnotationPresent(GameTest.class)) event.register(method);
    }
    private record Fixture(Player player, TradingPostBlockEntity post, BankBlockEntity bank, ItemStack wallet) {}
    private static Fixture fixture(GameTestHelper h) {
        h.setBlock(new BlockPos(1,1,1), BlockRegistry.TRADING_POST.get());
        h.setBlock(new BlockPos(2,1,1), BlockRegistry.BANK.get());
        TradingPostBlockEntity post = h.getBlockEntity(new BlockPos(1,1,1));
        BankBlockEntity bank = h.getBlockEntity(new BlockPos(2,1,1));
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(post.getBlockPos().getCenter());
        post.setOwner(player.getUUID()); bank.setSecurityOwner(player.getUUID(), "audit");
        post.setTradeStack(new ItemStack(Items.DIAMOND)); post.setTradeAmount(1); post.setTradePrice(10);
        var wallet = new ItemStack(ItemRegistry.WALLET.get()); player.getInventory().setItem(0, wallet);
        return new Fixture(player, post, bank, wallet);
    }
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void reducedCapacityPreservesReadAndPartialWithdrawal(GameTestHelper h) {
        var f = fixture(h);
        long capacity = CEconomyConfig.COMMON.walletCurrencyCapacity.get();
        f.wallet.set(DataComponentRegistry.WALLET_CURRENCY.get(), capacity + 100);
        var currency = ((WalletItem)f.wallet.getItem()).getCurrencyInventory(f.wallet);
        h.assertValueEqual(currency.getCurrency(), capacity + 100, "Getter truncated balance");
        h.assertFalse(currency.canDepositCurrency(1), "Over-capacity wallet accepted deposit");
        currency.withdrawCurrency(10);
        h.assertValueEqual(currency.getCurrency(), capacity + 90, "Partial withdrawal erased excess funds");
        currency.withdrawCurrency(100);
        currency.depositCurrency(10);
        h.assertValueEqual(currency.getCurrency(), capacity, "Wallet cannot refill within reduced capacity");
        h.succeed();
    }
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void ordinaryBuyerNeverConsumesPaymentWalletButBuysSpare(GameTestHelper h) {
        var f = fixture(h); f.post.setBuyMode(true);
        f.post.setTradeStack(new ItemStack(ItemRegistry.WALLET.get()));
        f.bank.getCurrencyInventory().setCurrency(100);
        h.assertTrue(OrdinaryTradeService.trade(f.post, f.player, 1) != null, "Payment wallet sold");
        h.assertTrue(f.player.getInventory().getItem(0) == f.wallet, "Rejected trade removed wallet");
        h.assertValueEqual(f.bank.getCurrencyInventory().getCurrency(), 100L, "Rejected sale debited bank");
        f.player.getInventory().setItem(1, new ItemStack(ItemRegistry.WALLET.get()));
        h.assertTrue(OrdinaryTradeService.trade(f.post, f.player, 1) == null, "Spare wallet sale rejected");
        h.assertTrue(f.player.getInventory().getItem(1).isEmpty(), "Spare wallet not consumed");
        h.assertTrue(CurrencyHelper.getCurrentWallet(f.player) == f.wallet, "Payment wallet detached");
        h.assertValueEqual(f.wallet.get(DataComponentRegistry.WALLET_CURRENCY.get()), 10L, "Payment missing");
        h.assertValueEqual(f.bank.getCurrencyInventory().getCurrency(), 90L, "Wrong bank debit");
        h.assertTrue(f.post.getItem(0).is(ItemRegistry.WALLET.get()), "Spare wallet not stocked");
        h.succeed();
    }
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void ordinaryFreeTradesNeedNoBankAndRetainSetPricing(GameTestHelper h) {
        var f = fixture(h); h.setBlock(new BlockPos(2,1,1), net.minecraft.world.level.block.Blocks.AIR);
        f.post.setTradeAmount(3); f.post.setTradePrice(0); f.post.setBuyMode(true);
        f.player.getInventory().setItem(1, new ItemStack(Items.DIAMOND, 6));
        h.assertTrue(OrdinaryTradeService.trade(f.post, f.player, 2) != null, "Partial set accepted");
        h.assertTrue(OrdinaryTradeService.trade(f.post, f.player, 3) == null, "Free finite sale requires a bank");
        f.post.setBuyMode(false);
        h.assertTrue(OrdinaryTradeService.trade(f.post, f.player, 3) == null, "Free finite purchase requires a bank");
        h.assertValueEqual(f.player.getInventory().getItem(1).getCount(), 6, "Free trade lost items");
        f.post.setAdminMode(true); f.post.setTradePrice(5);
        ((WalletItem)f.wallet.getItem()).getCurrencyInventory(f.wallet).setCurrency(100);
        h.assertTrue(OrdinaryTradeService.trade(f.post, f.player, 6) == null, "Fractional unit-price set rejected");
        h.assertValueEqual(f.wallet.get(DataComponentRegistry.WALLET_CURRENCY.get()), 90L, "Wrong authoritative set price");
        h.succeed();
    }
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void lateCurrencyFailureRestoresItemsBalancesAndLiveWallet(GameTestHelper h) {
        var f = fixture(h);
        long balance = CEconomyConfig.COMMON.walletCurrencyCapacity.get() + 100;
        f.wallet.set(DataComponentRegistry.WALLET_CURRENCY.get(), balance);
        var diamond = new ItemStack(Items.DIAMOND, 2);
        diamond.set(DataComponents.CUSTOM_NAME, Component.literal("Keep components"));
        f.post.setItem(0, diamond);
        var sources = TradeQuoteService.snapshot(f.player.getInventory());
        var stock = TradeQuoteService.snapshot(f.post);
        var after = new ArrayList<>(sources); after.set(1, diamond.copyWithCount(1));
        var stockAfter = new ArrayList<>(stock); stockAfter.set(0, diamond.copyWithCount(1));
        var silentBank = new BlockCurrencyInventory(1000) {
            @Override public void depositCurrency(long amount) { /* injected write failure */ }
        };
        var currency = ((WalletItem)f.wallet.getItem()).getCurrencyInventory(f.wallet);
        h.assertFalse(TradeTransaction.commit(f.player, f.post, f.wallet, currency, silentBank,
                sources, after, stock, stockAfter, balance, 0, -10), "Silent bank failure committed");
        h.assertTrue(TradeQuoteService.unchanged(f.player.getInventory(), sources), "Rollback changed player items");
        h.assertTrue(TradeQuoteService.unchanged(f.post, stock), "Rollback lost stock/components");
        h.assertTrue(f.player.getInventory().getItem(0) == f.wallet, "Rollback detached wallet");
        h.assertValueEqual(currency.getCurrency(), balance, "Rollback truncated original over-capacity balance");
        h.assertValueEqual(silentBank.getCurrency(), 0L, "Rollback credited bank");
        h.succeed();
    }
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void stockWriteFailureRollsBackOrdinarySaleAndDynamicPrice(GameTestHelper h) {
        var f = fixture(h);
        var post = new TradingPostBlockEntity(f.post.getBlockPos(), f.post.getBlockState()) {
            boolean fail = true;
            @Override public void setItem(int slot, ItemStack stack) {
                super.setItem(slot, stack);
                if (fail) { fail = false; throw new IllegalStateException("Injected stock write failure"); }
            }
        };
        h.getLevel().setBlockEntity(post); post.setOwner(f.player.getUUID());
        post.setBuyMode(true); post.setTradeStack(new ItemStack(Items.DIAMOND));
        post.getPriceState().configure(new TradeRow("test", true, false, "minecraft:diamond", 1, true, 10, 1, 1, 0));
        f.bank.getCurrencyInventory().setCurrency(100);
        f.player.getInventory().setItem(1, new ItemStack(Items.DIAMOND, 2));
        h.assertTrue(OrdinaryTradeService.trade(post, f.player, 1) != null, "Failed stock write reported success");
        h.assertValueEqual(f.player.getInventory().getItem(1).getCount(), 2, "Failed write consumed player item");
        h.assertTrue(post.isEmpty(), "Failed write kept buyer stock");
        h.assertValueEqual(f.bank.getCurrencyInventory().getCurrency(), 100L, "Failed write debited bank");
        h.assertValueEqual(f.wallet.getOrDefault(DataComponentRegistry.WALLET_CURRENCY.get(), 0L), 0L, "Failed write paid seller");
        h.assertValueEqual(post.getTradePrice(), 10L, "Failed write advanced price");
        h.succeed();
    }

    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void lateDebitExceptionRestoresInitiallyUnwrittenWalletExactly(GameTestHelper h) {
        var f = fixture(h);
        f.player.getInventory().setItem(1, new ItemStack(Items.DIAMOND, 2));
        var sources = TradeQuoteService.snapshot(f.player.getInventory());
        var stock = TradeQuoteService.snapshot(f.post);
        var after = new ArrayList<>(sources); after.set(1, new ItemStack(Items.DIAMOND));
        var stockAfter = new ArrayList<>(stock); stockAfter.set(0, new ItemStack(Items.DIAMOND));
        var bank = new BlockCurrencyInventory(1000) {
            @Override public void withdrawCurrency(long amount) {
                super.withdrawCurrency(amount);
                throw new IllegalStateException("Injected exception after bank debit");
            }
        };
        bank.setCurrency(100);
        var currency = ((WalletItem)f.wallet.getItem()).getCurrencyInventory(f.wallet);
        h.assertFalse(TradeTransaction.commit(f.player, f.post, f.wallet, currency, bank,
                sources, after, stock, stockAfter, 0, 100, 10), "Bank exception committed");
        h.assertTrue(TradeQuoteService.unchanged(f.player.getInventory(), sources), "Rollback changed wallet components/items");
        h.assertTrue(TradeQuoteService.unchanged(f.post, stock), "Rollback retained sold stock");
        h.assertTrue(!f.wallet.has(DataComponentRegistry.WALLET_CURRENCY.get()), "Rollback added a component to empty wallet");
        h.assertValueEqual(bank.getCurrency(), 100L, "Rollback did not restore debited bank");
        h.succeed();
    }

    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void purchaseOfAnotherWalletKeepsPaymentOnOriginalWallet(GameTestHelper h) {
        var f = fixture(h);
        f.player.getInventory().setItem(0, ItemStack.EMPTY);
        f.player.getInventory().setItem(10, f.wallet);
        f.wallet.set(DataComponentRegistry.WALLET_CURRENCY.get(), 100L);
        f.post.setTradeStack(new ItemStack(ItemRegistry.WALLET.get()));
        f.post.setItem(0, new ItemStack(ItemRegistry.WALLET.get()));
        h.assertTrue(OrdinaryTradeService.trade(f.post, f.player, 1) == null, "New preferred wallet prevented purchase");
        h.assertTrue(f.player.getInventory().getItem(0).is(ItemRegistry.WALLET.get()), "Purchased wallet missing");
        h.assertTrue(f.player.getInventory().getItem(10) == f.wallet, "Payment wallet detached");
        h.assertValueEqual(f.wallet.get(DataComponentRegistry.WALLET_CURRENCY.get()), 90L, "Wrong payment wallet debited");
        h.assertValueEqual(f.bank.getCurrencyInventory().getCurrency(), 10L, "Bank payment missing");
        h.succeed();
    }

    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void ordinaryTradeNotificationsCannotUndoSuccessfulPayment(GameTestHelper h) {
        var f = fixture(h);
        f.wallet.set(DataComponentRegistry.WALLET_CURRENCY.get(), 100L);
        f.post.setItem(0, new ItemStack(Items.DIAMOND, 2));
        var listener = new Object() {
            @SubscribeEvent public void completed(com.ashley.ceconomy.event.ItemTradeEvent.Buy event) {
                if (event.getPlayer() == f.player) throw new IllegalStateException("Injected notification failure");
            }
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(listener);
        try {
            h.assertTrue(OrdinaryTradeService.trade(f.post, f.player, 1) == null, "Listener failure reported a failed purchase");
            h.assertValueEqual(f.wallet.get(DataComponentRegistry.WALLET_CURRENCY.get()), 90L, "Listener failure reversed payment");
            h.assertValueEqual(f.bank.getCurrencyInventory().getCurrency(), 10L, "Listener failure reversed bank credit");
            h.assertValueEqual(f.post.getItem(0).getCount(), 1, "Listener failure reversed stock consumption");
            h.assertTrue(f.player.getInventory().getItem(1).is(Items.DIAMOND), "Listener failure removed purchased item");
        } finally { net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(listener); }
        h.succeed();
    }
}
