package com.ashley.ceconomy.registry;

import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.main.CEconomyRef;
import com.ashley.ceconomy.screen.handler.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuConstructor;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class ScreenHandlerTypeRegistry {

    // Deferred Register for MenuType (Screen Handlers)
    public static final DeferredRegister<MenuType<?>> MENU_TYPES = DeferredRegister.create(Registries.MENU, CEconomyRef.MOD_ID);

    public static final Supplier<MenuType<WalletScreenHandler>> WALLET =
            MENU_TYPES.register("wallet", () -> IMenuTypeExtension.create(WalletScreenHandler::new));


    public static final Supplier<MenuType<CheckScreenHandler>> CHECK =
            MENU_TYPES.register("check", () -> IMenuTypeExtension.create(CheckScreenHandler::new));


    public static final Supplier<MenuType<BankScreenHandler>> BANK =
            MENU_TYPES.register("bank", () -> IMenuTypeExtension.create(BankScreenHandler::new));

    public static final Supplier<MenuType<EnderBankScreenHandler>> ENDER_BANK =
            MENU_TYPES.register("ender_bank", () -> IMenuTypeExtension.create(EnderBankScreenHandler::new));


    public static final Supplier<MenuType<EditTradeScreenHandler>> EDIT_TRADE =
            MENU_TYPES.register("edit_trade", () -> IMenuTypeExtension.create(EditTradeScreenHandler::new));

    public static final Supplier<MenuType<BulkTradeScreenHandler>> BULK_TRADE =
            MENU_TYPES.register("bulk_trade", () -> IMenuTypeExtension.create(BulkTradeScreenHandler::new));

    public static void init(IEventBus modEventBus) {
        MENU_TYPES.register(modEventBus);
        CEconomyMain.LOGGER.info("Registering Screen Handler Types...");
    }
}
