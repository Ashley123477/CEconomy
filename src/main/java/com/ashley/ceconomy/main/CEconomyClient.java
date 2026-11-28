package com.ashley.ceconomy.main;


import com.ashley.ceconomy.block.entity.renderer.TradingPostBlockEntityRenderer;
import com.ashley.ceconomy.event.listener.WalletOverlayEventListener;
import com.ashley.ceconomy.event.listener.TradingPostOverlayEventListener;
import com.ashley.ceconomy.event.listener.ItemHelpTooltipEventListener;
import com.ashley.ceconomy.registry.BlockEntityTypeRegistry;
import com.ashley.ceconomy.registry.ScreenHandlerTypeRegistry;
import com.ashley.ceconomy.screen.*;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;


@Mod(value = CEconomyRef.MOD_ID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = CEconomyRef.MOD_ID, value = Dist.CLIENT)

public class CEconomyClient {

    public CEconomyClient() {
        com.ashley.ceconomy.client.GlfwWindowGuard.install();
    }

    public static void init() {
        CEconomyMain.LOGGER.info("Initializing Client...");
    }

    // This registers screens for menu types
    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ScreenHandlerTypeRegistry.WALLET.get(), WalletScreen::new);
        event.register(ScreenHandlerTypeRegistry.CHECK.get(), CheckScreen::new);
        event.register(ScreenHandlerTypeRegistry.BANK.get(), BankScreen::new);
        event.register(ScreenHandlerTypeRegistry.ENDER_BANK.get(), EnderBankScreen::new);
        event.register(ScreenHandlerTypeRegistry.EDIT_TRADE.get(), EditTradeScreen::new);
        event.register(ScreenHandlerTypeRegistry.BULK_TRADE.get(), BulkTradeScreen::new);
    }

    // General client setup for block entity renderers and event listeners
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            // Register Block Entity Renderers
            BlockEntityRenderers.register(BlockEntityTypeRegistry.TRADING_POST.get(), TradingPostBlockEntityRenderer::new);

            // Event Listener Initialization
            WalletOverlayEventListener.register();
            TradingPostOverlayEventListener.register();
            ItemHelpTooltipEventListener.register();

            CEconomyMain.LOGGER.info("Client setup complete!");
        });
    }
}
