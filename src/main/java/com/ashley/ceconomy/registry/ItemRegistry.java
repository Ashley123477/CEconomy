package com.ashley.ceconomy.registry;

import com.ashley.ceconomy.config.CEconomyConfig;
import com.ashley.ceconomy.item.CheckItem;
import com.ashley.ceconomy.item.CoinItem;
import com.ashley.ceconomy.item.MoneyBagItem;
import com.ashley.ceconomy.item.WalletItem;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.main.CEconomyRef;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class ItemRegistry {


    // Deferred Register for items
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, CEconomyRef.MOD_ID);


    // Items
    public static final Supplier<Item> RARITANIUM = ITEMS.register("raritanium",
            () -> new Item(new Item.Properties()));

    // Coins
    public static final Supplier<Item> COPPER_COIN = ITEMS.register("copper_coin",
            () -> new CoinItem(BlockRegistry.COPPER_COIN_STACK.get()));
    public static final Supplier<Item> SILVER_COIN = ITEMS.register("silver_coin",
            () -> new CoinItem(BlockRegistry.SILVER_COIN_STACK.get()));
    public static final Supplier<Item> GOLD_COIN = ITEMS.register("gold_coin",
            () -> new CoinItem(BlockRegistry.GOLD_COIN_STACK.get()));
    public static final Supplier<Item> PLATINUM_COIN = ITEMS.register("platinum_coin",
            () -> new CoinItem(BlockRegistry.PLATINUM_COIN_STACK.get()));
    public static final Supplier<Item> DIAMOND_COIN = ITEMS.register("diamond_coin",
            () -> new CoinItem(BlockRegistry.DIAMOND_COIN_STACK.get()));
    public static final Supplier<Item> NETHERITE_COIN = ITEMS.register("netherite_coin",
            () -> new CoinItem(BlockRegistry.NETHERITE_COIN_STACK.get()));

    // Money Bags
    public static final Supplier<Item> CHEAP_MONEY_BAG = ITEMS.register("cheap_money_bag",
            () -> new MoneyBagItem(() -> CEconomyConfig.COMMON.cheapMoneyBagMinAmount.get(),
                    () -> CEconomyConfig.COMMON.cheapMoneyBagMaxAmount.get()));

    public static final Supplier<Item> RICH_MONEY_BAG = ITEMS.register("rich_money_bag",
            () -> new MoneyBagItem(() -> CEconomyConfig.COMMON.richMoneyBagMinAmount.get(),
                    () -> CEconomyConfig.COMMON.richMoneyBagMaxAmount.get()));




    // Other Items
    public static final Supplier<Item> WALLET = ITEMS.register("wallet",
            () -> new WalletItem());
    public static final Supplier<Item> CHECK = ITEMS.register("check",
            () -> new CheckItem());


    public static ItemStack getFullWallet() {
        ItemStack fullWallet = new ItemStack(WALLET.get());
        if (fullWallet.getItem() instanceof WalletItem walletItem) {
            walletItem.getCurrencyInventory(fullWallet).setCurrency(CEconomyConfig.COMMON.walletCurrencyCapacity.get());
        }
        return fullWallet;
    }

    public static void init() {
        // Register the DeferredRegister to the event bus
        CEconomyMain.LOGGER.info("Registering Items...");
    }
}
