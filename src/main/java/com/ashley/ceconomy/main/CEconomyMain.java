package com.ashley.ceconomy.main;

import com.ashley.ceconomy.config.CEconomyConfig;
import com.ashley.ceconomy.event.listener.BlockBreakListener;
import com.ashley.ceconomy.event.listener.BlockPlaceListener;
import com.ashley.ceconomy.event.listener.CurrencyEventListener;
import com.ashley.ceconomy.event.listener.ValuableItemsEventListener;
import com.ashley.ceconomy.handler.PlayerDataHandler;
import com.ashley.ceconomy.registry.*;
import com.ashley.ceconomy.trades.TradeManager;
import com.ashley.ceconomy.tab.CETab;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

@Mod(CEconomyRef.MOD_ID) // Annotation marks this as the main mod class
public class CEconomyMain {

    public static boolean isDebugMode() {
        return false;
    }

    public static final Logger LOGGER = LogUtils.getLogger();

    public CEconomyMain(IEventBus modEventBus, ModContainer modContainer) {
        LOGGER.info("Initializing CEconomyMain...");
        com.ashley.ceconomy.trades.OptionalTradeItemAdapters.register(ModList.get()::isLoaded);
        LOGGER.info("Registering commonSetup listener...");
        LOGGER.info("commonSetup listener registered!");

        modEventBus.addListener(this::commonSetup);
        // Explicit provider so NeoForge's generic Container fallback never exposes extractable stock.
        modEventBus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) ->
                event.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,
                        BlockEntityTypeRegistry.TRADING_POST.get(), (post, side) -> post.getAutomationItemHandler()));
        modEventBus.register(CEconomyConfig.class);

        modContainer.registerConfig(ModConfig.Type.COMMON, CEconomyConfig.COMMON_SPEC);
        modContainer.registerConfig(ModConfig.Type.CLIENT, CEconomyConfig.CLIENT_SPEC);


        // Register other event handlers (if needed)
        NeoForge.EVENT_BUS.addListener(this::onServerStarting);
        NeoForge.EVENT_BUS.addListener(this::registerReloadListeners);
        NeoForge.EVENT_BUS.addListener(TradeManager::started);
        NeoForge.EVENT_BUS.addListener(TradeManager::stopped);
        NeoForge.EVENT_BUS.addListener(com.ashley.ceconomy.trades.TradeDirectory::pruneUnloaded);
        NeoForge.EVENT_BUS.addListener(TradeManager::commands);
        NeoForge.EVENT_BUS.addListener(com.ashley.ceconomy.api.trade.TradeMatchCommands::register);
        NeoForge.EVENT_BUS.addListener(com.ashley.ceconomy.trades.TradeFinder::commands);
        NeoForge.EVENT_BUS.addListener(com.ashley.ceconomy.trades.TradeFinder::tick);
        NeoForge.EVENT_BUS.addListener(com.ashley.ceconomy.trades.TradeFinder::loggedOut);
        NeoForge.EVENT_BUS.addListener(com.ashley.ceconomy.trades.TradeFinder::stopped);

        BlockRegistry.BLOCKS.register(modEventBus);
        BlockRegistry.ITEMS.register(modEventBus);
        ItemRegistry.ITEMS.register(modEventBus);
        BlockEntityTypeRegistry.BLOCK_ENTITY_TYPES.register(modEventBus);
        DataComponentRegistry.registerComponents(modEventBus);
        CETab.CREATIVE_TABS.register(modEventBus);
        SoundEventRegistry.SOUND_EVENTS.register(modEventBus);
        ScreenHandlerTypeRegistry.MENU_TYPES.register(modEventBus);


        NeoForge.EVENT_BUS.register(PlayerDataHandler.class);
        NeoForge.EVENT_BUS.register(BlockBreakListener.class);
        NeoForge.EVENT_BUS.register(BlockPlaceListener.class);

        // DataGenerators registers itself with @EventBusSubscriber; adding it here too made datagen fail.
        modEventBus.addListener(PacketRegistry::registerPackets);
        LOGGER.info("Initializing Main...");
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        LOGGER.info("commonSetup method triggered!");
        try {
            CurrencyEventListener.init();
            ValuableItemsEventListener.init();
            LOGGER.info("Common setup complete!");
        } catch (Exception e) {
            LOGGER.error("Error during commonSetup: ", e);
        }
    }


    private void onServerStarting(ServerStartingEvent event) {
        // Server starting logic
        LOGGER.info("Server is starting...");
    }

    public static boolean ftbTeamsLoaded() {
        return ModList.get().isLoaded(CEconomyRef.FTB_TEAMS_ID);
    }
    public static boolean curiosLoaded() {
        return ModList.get().isLoaded(CEconomyRef.CURIOS_ID);
    }
    public static boolean cplotsLoaded() {
        return ModList.get().isLoaded(CEconomyRef.CPLOTS_ID);
    }

    private void registerReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new ValuableItemReloadListener());
    }
}
