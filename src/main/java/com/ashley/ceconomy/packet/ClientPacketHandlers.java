package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.api.currency.inventory.EnderCurrencyInventory;
import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.screen.BulkTradeScreen;
import com.ashley.ceconomy.screen.EditTradeScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Client-only packet effects, kept out of payload classes loaded by dedicated servers. */
final class ClientPacketHandlers {

    private ClientPacketHandlers() {
    }

    static void showTradeFinder(TradeFindSnapshot snapshot) {
        com.ashley.ceconomy.screen.TradeFindScreen.receive(snapshot);
    }

    static void matchingQuote(MatchingQuoteSyncPacket packet) {
        var player = Minecraft.getInstance().player;
        if (player != null && player.containerMenu instanceof com.ashley.ceconomy.screen.handler.BulkTradeScreenHandler menu
                && menu.containerId == packet.menuId() && menu.getTradingPost() != null
                && menu.getTradingPost().getBlockPos().equals(packet.pos()))
            menu.updateMatchingDisplay(packet.display(), packet.status(), packet.sets());
    }

    static void inventorySale(InventorySellSyncPacket packet) {
        var mc=Minecraft.getInstance();var player=mc.player;
        if(player!=null && player.containerMenu instanceof com.ashley.ceconomy.screen.handler.BulkTradeScreenHandler menu
                && menu.containerId==packet.menuId() && menu.getTradingPost()!=null && menu.getTradingPost().getBlockPos().equals(packet.pos())) {
            menu.updateInventoryDisplay(packet.display());
            if(mc.screen instanceof com.ashley.ceconomy.screen.BulkTradeScreen screen)screen.inventorySaleResult(packet);
        }
    }

    static void syncEnderBank(Player player, long currency) {
        new EnderCurrencyInventory(player).setCurrency(currency);
        if (CEconomyMain.isDebugMode()) {
            System.out.println("Bank currency updated on client: " + currency);
        }
    }

    static void showBroadcast(Player player, String message) {
        player.sendSystemMessage(Component.literal(message));
    }

    static void showTradeError(String message) {
        if (Minecraft.getInstance().screen instanceof BulkTradeScreen screen) {
            screen.getErrorSystem().showError(Component.translatable(message));
        }
    }

    static void syncBuyMode(Player player, BlockPos pos, boolean buyMode) {
        BlockEntity blockEntity = player.level().getBlockEntity(pos);
        if (blockEntity instanceof TradingPostBlockEntity tradingPost) {
            tradingPost.setBuyMode(buyMode);
        }
        if (Minecraft.getInstance().screen instanceof EditTradeScreen screen) {
            screen.updateBuyModeButtonState(buyMode);
        }
    }
}
