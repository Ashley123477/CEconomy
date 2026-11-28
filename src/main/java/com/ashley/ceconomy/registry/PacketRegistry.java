package com.ashley.ceconomy.registry;

import com.ashley.ceconomy.packet.*;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.main.CEconomyRef;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public class PacketRegistry {

    public static void registerPackets(RegisterPayloadHandlersEvent event) {
        if (CEconomyMain.isDebugMode()) {
            System.out.println("PacketRegistry: Starting packet registration...");
        }

        // Trade Finder requests and responses include bounded server-side location pages.
        var registrar = event.registrar(CEconomyRef.MOD_ID + ":main:10");
        registrar.playToServer(InventorySellPacket.TYPE, InventorySellPacket.STREAM_CODEC, InventorySellPacket::handle);
        registrar.playToClient(InventorySellSyncPacket.TYPE, InventorySellSyncPacket.STREAM_CODEC, InventorySellSyncPacket::handle);
        registrar.playToServer(TradeFindRequest.TYPE, TradeFindRequest.STREAM_CODEC, TradeFindRequest::handle);
        registrar.playToClient(TradeFindSnapshot.TYPE, TradeFindSnapshot.STREAM_CODEC, TradeFindSnapshot::handle);
        registrar.playToServer(TradingPostVisibilityPacket.TYPE, TradingPostVisibilityPacket.STREAM_CODEC, TradingPostVisibilityPacket::handle);
        registrar.commonToServer(MatchingQuotePacket.TYPE, MatchingQuotePacket.STREAM_CODEC, MatchingQuotePacket::handle);
        registrar.commonToClient(MatchingQuoteSyncPacket.TYPE, MatchingQuoteSyncPacket.STREAM_CODEC, MatchingQuoteSyncPacket::handle);

        // Register the BankDepositPacket with StreamCodec
        registrar.commonToServer(BankDepositPacket.TYPE, BankDepositPacket.STREAM_CODEC,
                BankDepositPacket::handle);

        registrar.commonToClient(BankSyncPacket.TYPE, BankSyncPacket.STREAM_CODEC,
                BankSyncPacket::handle);

        registrar.commonToServer(BankWithdrawPacket.TYPE, BankWithdrawPacket.STREAM_CODEC,
                BankWithdrawPacket::handle
        );

        registrar.commonToServer(CheckWritePacket.TYPE, CheckWritePacket.STREAM_CODEC,
                CheckWritePacket::handle
        );

        registrar.commonToServer(EnderBankDepositPacket.TYPE, EnderBankDepositPacket.STREAM_CODEC,
                EnderBankDepositPacket::handle
        );

        registrar.commonToClient(EnderBankSyncPacket.TYPE, EnderBankSyncPacket.STREAM_CODEC,
                EnderBankSyncPacket::handle
        );

        registrar.commonToServer(EnderBankWithdrawPacket.TYPE, EnderBankWithdrawPacket.STREAM_CODEC,
                EnderBankWithdrawPacket::handle
        );

        registrar.commonToServer(TradingPostBroadcastC2SPacket.TYPE, TradingPostBroadcastC2SPacket.STREAM_CODEC,
                TradingPostBroadcastC2SPacket::handle
        );

        registrar.commonToClient(TradingPostBroadcastS2CPacket.TYPE, TradingPostBroadcastS2CPacket.STREAM_CODEC,
                TradingPostBroadcastS2CPacket::handle
        );

        registrar.playToServer(TradingPostBulkTradePacket.TYPE, TradingPostBulkTradePacket.STREAM_CODEC,
                TradingPostBulkTradePacket::handle
        );

        registrar.commonToServer(TradingPostOpenEditTrade.TYPE, TradingPostOpenEditTrade.STREAM_CODEC,
                TradingPostOpenEditTrade::handle
        );

        registrar.commonToClient(TradingPostSendErrorMessage.TYPE, TradingPostSendErrorMessage.STREAM_CODEC,
                TradingPostSendErrorMessage::handle
        );

        registrar.commonToServer(TradingPostSetBuyModeC2SPacket.TYPE, TradingPostSetBuyModeC2SPacket.STREAM_CODEC,
                TradingPostSetBuyModeC2SPacket::handle
        );

        registrar.commonToClient(TradingPostSetBuyModeS2CPacket.TYPE, TradingPostSetBuyModeS2CPacket.STREAM_CODEC,
                TradingPostSetBuyModeS2CPacket::handle
        );

        registrar.commonToServer(TradingPostSetTradeAmountC2SPacket.TYPE, TradingPostSetTradeAmountC2SPacket.STREAM_CODEC,
                TradingPostSetTradeAmountC2SPacket::handle
        );

        registrar.commonToClient(TradingPostSetTradeAmountS2CPacket.TYPE, TradingPostSetTradeAmountS2CPacket.STREAM_CODEC,
                TradingPostSetTradeAmountS2CPacket::handle
        );

        registrar.commonToClient(TradingPostSetTradePriceS2CPacket.TYPE, TradingPostSetTradePriceS2CPacket.STREAM_CODEC,
                TradingPostSetTradePriceS2CPacket::handle
        );

        registrar.commonToServer(TradingPostSetTradePriceC2SPacket.TYPE, TradingPostSetTradePriceC2SPacket.STREAM_CODEC,
                TradingPostSetTradePriceC2SPacket::handle
        );

        registrar.playToServer(TradingPostSetTradeStackC2SPacket.TYPE, TradingPostSetTradeStackC2SPacket.STREAM_CODEC,
                TradingPostSetTradeStackC2SPacket::handle
        );

        registrar.playToClient(TradingPostSetTradeStackS2CPacket.TYPE, TradingPostSetTradeStackS2CPacket.STREAM_CODEC,
                TradingPostSetTradeStackS2CPacket::handle
        );

        registrar.commonToClient(ValuableItemsPacket.TYPE, ValuableItemsPacket.STREAM_CODEC,
                ValuableItemsPacket::handle
        );

        registrar.commonToServer(WalletDepositPacket.TYPE, WalletDepositPacket.STREAM_CODEC,
                WalletDepositPacket::handle
        );

        registrar.commonToClient(WalletSyncPacket.TYPE, WalletSyncPacket.STREAM_CODEC,
                WalletSyncPacket::handle
        );

        registrar.commonToServer(WalletWithdrawPacket.TYPE, WalletWithdrawPacket.STREAM_CODEC,
                WalletWithdrawPacket::handle
        );


        if (CEconomyMain.isDebugMode()) {
            System.out.println("PacketRegistry: Finished packet registration.");
        }
    }
}
