package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.api.security.SecurityHelper;
import com.ashley.ceconomy.api.security.SecurityAction;
import com.ashley.ceconomy.block.entity.BankBlockEntity;
import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.ceconomy.screen.handler.BankScreenHandler;
import com.ashley.ceconomy.screen.handler.BulkTradeScreenHandler;
import com.ashley.ceconomy.screen.handler.EditTradeScreenHandler;
import com.ashley.ceconomy.screen.handler.EnderBankScreenHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/**
 * Resolves block entities from the server-owned menu instead of trusting a
 * position supplied by the client. This also prevents packets from being used
 * after a screen has closed or while the player is too far from the block.
 */
final class ServerPacketValidation {

    private ServerPacketValidation() {
    }

    static BankBlockEntity getOpenBank(ServerPlayer player, BlockPos requestedPos) {
        if (!(player.containerMenu instanceof BankScreenHandler handler)) {
            return null;
        }

        BankBlockEntity bank = handler.getBank();
        return bank != null
                && bank.getBlockPos().equals(requestedPos)
                && handler.stillValid(player)
                && bank.canPlayerAccess(player)
                ? bank
                : null;
    }

    static EnderBankScreenHandler getOpenEnderBank(ServerPlayer player) {
        if (player.containerMenu instanceof EnderBankScreenHandler handler
                && handler.stillValid(player)) {
            return handler;
        }
        return null;
    }

    static TradingPostBlockEntity getOpenTradingPostEditor(ServerPlayer player, BlockPos requestedPos) {
        if (!(player.containerMenu instanceof EditTradeScreenHandler handler)) {
            return null;
        }

        TradingPostBlockEntity tradingPost = handler.getTradingPost();
        return isMatchingTradingPost(player, requestedPos, tradingPost, handler.stillValid(player))
                && SecurityHelper.canAccess(player, tradingPost, SecurityAction.CONFIGURE)
                ? tradingPost
                : null;
    }

    static TradingPostBlockEntity getOpenBulkTradingPost(ServerPlayer player, BlockPos requestedPos) {
        if (!(player.containerMenu instanceof BulkTradeScreenHandler handler)) {
            return null;
        }

        TradingPostBlockEntity tradingPost = handler.getTradingPost();
        return isMatchingTradingPost(player, requestedPos, tradingPost, handler.stillValid(player))
                ? tradingPost
                : null;
    }

    static TradingPostBlockEntity getOpenBulkTradingPostEditor(ServerPlayer player, BlockPos requestedPos) {
        if (!(player.containerMenu instanceof BulkTradeScreenHandler handler) || !handler.canAccessEdit()) {
            return null;
        }

        TradingPostBlockEntity tradingPost = handler.getTradingPost();
        return isMatchingTradingPost(player, requestedPos, tradingPost, handler.stillValid(player))
                && SecurityHelper.canAccess(player, tradingPost, SecurityAction.CONFIGURE)
                ? tradingPost
                : null;
    }

    private static boolean isMatchingTradingPost(ServerPlayer player, BlockPos requestedPos,
                                                 TradingPostBlockEntity tradingPost, boolean menuValid) {
        return tradingPost != null
                && tradingPost.getBlockPos().equals(requestedPos)
                && tradingPost.getLevel() == player.level()
                && menuValid;
    }
}
