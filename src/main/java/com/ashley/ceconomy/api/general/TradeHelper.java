package com.ashley.ceconomy.api.general;

import com.ashley.ceconomy.api.currency.inventory.ItemCurrencyInventory;
import com.ashley.ceconomy.api.message.OverlayMessageHelper;
import com.ashley.ceconomy.api.trade.OrdinaryTradeService;
import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.ceconomy.packet.TradingPostSendErrorMessage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

/** Compatibility entry points; ordinary trades share an authoritative transaction. */
public class TradeHelper {
    public static void handleTrade(TradingPostBlockEntity post, long price, int amount, Level world, Player player) {
        if (player.level().isClientSide) return;
        handleTrade(post, amount, player, null);
    }

    public static void handleTrade(TradingPostBlockEntity post, int amount, Player player,
                                   OrdinaryTradeService.ExpectedTerms expected) {
        if (player.level().isClientSide) return;
        String error = OrdinaryTradeService.trade(post, player, amount, expected);
        if (error != null) sendErrorMsg(error, player);
    }

    public static void handleSell(TradingPostBlockEntity post, ItemStack stack, long price, int amount,
                                  Player player, ItemCurrencyInventory wallet) {
        if (post.isBuyMode()) handleTrade(post, price, amount, player.level(), player);
    }

    public static void handlePurchase(TradingPostBlockEntity post, ItemStack stack, long price, int amount,
                                      Player player, ItemCurrencyInventory wallet) {
        if (!post.isBuyMode()) handleTrade(post, price, amount, player.level(), player);
    }

    private static void sendErrorMsg(String message, Player player) {
        OverlayMessageHelper.displayErrorMsg(Component.translatable(message), player);
        if (player instanceof ServerPlayer serverPlayer) TradingPostSendErrorMessage.sendToClient(serverPlayer, message);
    }
}
