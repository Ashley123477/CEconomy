package com.ashley.ceconomy.registry;

import com.ashley.ceconomy.block.entity.*;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.main.CEconomyRef;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class BlockEntityTypeRegistry {

    // Register a DeferredRegister for block entity types
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, CEconomyRef.MOD_ID);

    // Register each block entity type
    public static final Supplier<BlockEntityType<CurrencyNetworkCableBlockEntity>> CURRENCY_NETWORK_CABLE =
            BLOCK_ENTITY_TYPES.register("currency_network_cable",
                    () -> BlockEntityType.Builder.of(CurrencyNetworkCableBlockEntity::new,
                            BlockRegistry.CURRENCY_NETWORK_CABLE.get(), BlockRegistry.CURRENCY_NETWORK_CABLE_BLOCK.get()).build(null));

    public static final Supplier<BlockEntityType<CurrencyNetworkGateBlockEntity>> CURRENCY_NETWORK_GATE =
            BLOCK_ENTITY_TYPES.register("currency_network_gate",
                    () -> BlockEntityType.Builder.of(CurrencyNetworkGateBlockEntity::new,
                            BlockRegistry.CURRENCY_NETWORK_GATE.get()).build(null));

    public static final Supplier<BlockEntityType<BankBlockEntity>> BANK =
            BLOCK_ENTITY_TYPES.register("bank",
                    () -> BlockEntityType.Builder.of(BankBlockEntity::new,
                            BlockRegistry.BANK.get()).build(null));

    public static final Supplier<BlockEntityType<EnderBankBlockEntity>> ENDER_BANK =
            BLOCK_ENTITY_TYPES.register("ender_bank",
                    () -> BlockEntityType.Builder.of(EnderBankBlockEntity::new,
                            BlockRegistry.ENDER_BANK.get()).build(null));

    public static final Supplier<BlockEntityType<TradingPostBlockEntity>> TRADING_POST =
            BLOCK_ENTITY_TYPES.register("trading_post",
                    () -> BlockEntityType.Builder.of(TradingPostBlockEntity::new,
                           BlockRegistry.TRADING_POST.get()).build(null));

    // Call this method in your main mod class to register the block entity types
    public static void init() {
        CEconomyMain.LOGGER.info("Registering Block Entity Types...");
    }
}
