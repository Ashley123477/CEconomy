package com.ashley.ceconomy.event.listener;

import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.packet.ValuableItemsPacket;
import com.ashley.ceconomy.registry.ValuableItemReloadListener;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;

public class ValuableItemsEventListener {

    public static void init() {
        // Register the event listener
        NeoForge.EVENT_BUS.register(new ValuableItemsEventListener());
    }

    @SubscribeEvent
    public void onDatapackSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() != null) {
            ValuableItemsPacket.sendToPlayer(event.getPlayer(), ValuableItemReloadListener.getValuableItems());
        } else {
            for (ServerPlayer player : event.getPlayerList().getPlayers())
                ValuableItemsPacket.sendToPlayer(player, ValuableItemReloadListener.getValuableItems());
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            // Sync valuable items to the player when they join
            CEconomyMain.LOGGER.info("Player joined! Re-syncing Valuable Items to them...");
            ValuableItemsPacket.sendToPlayer(serverPlayer, ValuableItemReloadListener.getValuableItems());
        }
    }
}
