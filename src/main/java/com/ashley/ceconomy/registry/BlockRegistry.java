package com.ashley.ceconomy.registry;

import com.ashley.ceconomy.block.*;
import com.ashley.ceconomy.item.BankBlockItem;
import com.ashley.ceconomy.main.CEconomyRef;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class BlockRegistry {

    // Deferred Registers for Blocks and Items
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, CEconomyRef.MOD_ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, CEconomyRef.MOD_ID);

    public static final BlockBehaviour.Properties CURRENCY_NETWORK_BLOCK_PROPERTIES = BlockBehaviour.Properties.of().mapColor(MapColor.METAL).requiresCorrectToolForDrops().strength(2.0F, 1.0F).sound(SoundType.METAL);


    // Blocks
    public static final Supplier<Block> DEEPSLATE_RARITANIUM_ORE = registerBlockWithItem("deepslate_raritanium_ore", () -> new RaritaniumOreBlock(4.5F, SoundType.DEEPSLATE, MapColor.DEEPSLATE));
    public static final Supplier<Block> RARITANIUM_ORE = registerBlockWithItem("raritanium_ore", () -> new RaritaniumOreBlock(3.0f, SoundType.STONE, MapColor.STONE));

    public static final Supplier<Block> COPPER_COIN_STACK = registerBlockWithItem("copper_coin_stack", CoinStackBlock::new);
    public static final Supplier<Block> SILVER_COIN_STACK = registerBlockWithItem("silver_coin_stack", CoinStackBlock::new);
    public static final Supplier<Block> GOLD_COIN_STACK = registerBlockWithItem("gold_coin_stack", CoinStackBlock::new);
    public static final Supplier<Block> PLATINUM_COIN_STACK = registerBlockWithItem("platinum_coin_stack", CoinStackBlock::new);
    public static final Supplier<Block> DIAMOND_COIN_STACK = registerBlockWithItem("diamond_coin_stack", CoinStackBlock::new);
    public static final Supplier<Block> NETHERITE_COIN_STACK = registerBlockWithItem("netherite_coin_stack", CoinStackBlock::new);

    public static final Supplier<Block> CURRENCY_NETWORK_CABLE = registerBlockWithItem("currency_network_cable", () -> new CurrencyNetworkCableBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0F, 1.0F).sound(SoundType.METAL)));
    public static final Supplier<Block> CURRENCY_NETWORK_CABLE_BLOCK = registerBlockWithItem("currency_network_cable_block", () -> new CurrencyNetworkCableFullBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0F, 1.0F).sound(SoundType.METAL)));
    public static final Supplier<Block> CURRENCY_NETWORK_GATE = registerBlockWithItem("currency_network_gate", () -> new CurrencyNetworkGateBlock(BlockBehaviour.Properties.of().strength(1.5F).sound(SoundType.METAL)) );


    public static final Supplier<Block> BANK = BLOCKS.register("bank", () -> new BankBlock(BlockBehaviour.Properties.of().strength(3.0F, 3_600_000.0F)));
    public static final Supplier<Item> BANK_ITEM = ITEMS.register("bank_item", () -> new BankBlockItem(BANK.get(), new Item.Properties()));

    public static final Supplier<Block> ENDER_BANK = registerBlockWithItem("ender_bank", () -> new EnderBankBlock(BlockBehaviour.Properties.of().strength(3.0F, 3.0F)));
    public static final Supplier<Block> TRADING_POST = registerBlockWithItem("trading_post", () -> new TradingPostBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).requiresCorrectToolForDrops().strength(2.0F, 3_600_000.0F).sound(SoundType.METAL)));

    // Helper Methods
    private static Supplier<Block> registerBlock(String name, Supplier<Block> block) {
        return BLOCKS.register(name, block);
    }

    private static <T extends Block> Supplier<T> registerBlockWithItem(String name, Supplier<T> block) {
        Supplier<T> registeredBlock = BLOCKS.register(name, block);
        ITEMS.register(name, () -> new BlockItem(registeredBlock.get(), new Item.Properties()));
        return registeredBlock;
    }


    private static <T extends Block> Supplier<T> registerBlockWithCustomItem(String name, Supplier<T> blockSupplier, Supplier<Item> itemSupplier) {
        Supplier<T> block = BLOCKS.register(name, blockSupplier); // Register the block
        ITEMS.register(name, () -> itemSupplier.get()); // Register the custom item
        return block;
    }

    public static void init() {
        // Called in the mod's main class to register the DeferredRegisters
    }
}
