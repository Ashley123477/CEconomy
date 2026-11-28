package com.ashley.ceconomy.screen.handler;

import com.ashley.ceconomy.api.screen.handler.BaseScreenHandler;
import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.registry.ScreenHandlerTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

public class BulkTradeScreenHandler extends BaseScreenHandler {

    private TradingPostBlockEntity tradingPost;
    private final boolean canAccessEdit;
    private com.ashley.ceconomy.api.trade.TradeQuoteService.Quote matchingQuote;
    private com.ashley.ceconomy.api.trade.TradeQuoteService.Display matchingDisplay;
    private String matchingStatus = "";
    private int matchingSets;
    private long matchingExpiry;
    private com.ashley.ceconomy.api.trade.InventorySellService.Catalog inventoryCatalog;
    private com.ashley.ceconomy.api.trade.InventorySellService.Display inventoryDisplay;
    private long inventoryDisplayExpiry;
    private long lastInventoryRefresh = Long.MIN_VALUE / 2, lastInventorySale = Long.MIN_VALUE / 2;
    public com.ashley.ceconomy.api.trade.InventorySellService.Catalog getInventoryCatalog() { return inventoryCatalog; }
    public void setInventoryCatalog(com.ashley.ceconomy.api.trade.InventorySellService.Catalog value) { inventoryCatalog=value; }
    public boolean allowInventoryRefresh(long tick) { if(tick-lastInventoryRefresh<5)return false;lastInventoryRefresh=tick;return true; }
    private long lastQuoteRequest = Long.MIN_VALUE / 2;
    /** At most one fresh matching quote per menu per server tick. */
    public boolean allowQuoteRequest(long tick) { if(tick<=lastQuoteRequest)return false;lastQuoteRequest=tick;return true; }
    public boolean allowInventorySale(long tick) { if(tick<=lastInventorySale)return false;lastInventorySale=tick;return true; }
    public void updateInventoryDisplay(com.ashley.ceconomy.api.trade.InventorySellService.Display display) {
        inventoryDisplay=display;inventoryDisplayExpiry=net.minecraft.Util.getMillis()+(display==null?0:display.lifetimeTicks()*50L);
    }
    public com.ashley.ceconomy.api.trade.InventorySellService.Display getInventoryDisplay() {
        return net.minecraft.Util.getMillis()<inventoryDisplayExpiry?inventoryDisplay:null;
    }
    public void setMatchingQuote(com.ashley.ceconomy.api.trade.TradeQuoteService.Quote quote) { matchingQuote = quote; }
    public com.ashley.ceconomy.api.trade.TradeQuoteService.Quote takeMatchingQuote(java.util.UUID id) {
        if (matchingQuote == null || !matchingQuote.display().id().equals(id)) return null;
        var quote = matchingQuote; matchingQuote = null; return quote;
    }
    public void updateMatchingDisplay(com.ashley.ceconomy.api.trade.TradeQuoteService.Display display, String status, int sets) {
        matchingDisplay = display; matchingStatus = status; matchingSets = sets;
        matchingExpiry = net.minecraft.Util.getMillis() + (display == null ? 0 : display.lifetimeTicks() * 50L);
    }
    public com.ashley.ceconomy.api.trade.TradeQuoteService.Display getMatchingDisplay() {
        return net.minecraft.Util.getMillis() < matchingExpiry ? matchingDisplay : null;
    }
    public String getMatchingStatus() { return matchingStatus; }
    public int getMatchingSets() { return matchingSets; }
    @Override public void removed(Player player) { matchingQuote = null; inventoryCatalog=null; inventoryDisplay=null; super.removed(player); }

    public BulkTradeScreenHandler(int syncId, Inventory playerInventory, FriendlyByteBuf data) {
        this(syncId, playerInventory, getBlockEntity(playerInventory, data.readBlockPos()), data.readBoolean());
    }

    public BulkTradeScreenHandler(int syncId, Inventory playerInventory, BlockEntity blockEntity, boolean canAccessEdit) {
        super(ScreenHandlerTypeRegistry.BULK_TRADE.get(), syncId);
        if (blockEntity instanceof TradingPostBlockEntity tradingPost) {
            this.tradingPost = tradingPost;
        } else {
            // On the client the block entity may be missing or of the wrong type when
            // the open-screen packet is processed; continue with a null trading post
            // so the menu can auto-close instead of throwing.
            CEconomyMain.LOGGER.warn("BulkTradeScreenHandler: Expected a TradingPostBlockEntity ("
                    + (blockEntity == null ? "null" : blockEntity.getClass().getSimpleName())
                    + "); opening menu with a null trading post");
            this.tradingPost = null;
        }
        this.canAccessEdit = canAccessEdit;
        addPlayerInventory(playerInventory, 115);
    }

    @Override
    public boolean stillValid(Player player) {
        if (tradingPost == null) {
            return false;
        }

        BlockPos pos = tradingPost.getBlockPos();
        return player.level().getBlockEntity(pos) == tradingPost
                && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0
                && (player.level().isClientSide || com.ashley.ceconomy.api.security.SecurityHelper.canAccess(
                        player, tradingPost, com.ashley.ceconomy.api.security.SecurityAction.USE));
    }

    @Override
    public int getContainerSize() {
        return 0; // Update if the container has slots
    }

    public TradingPostBlockEntity getTradingPost() {
        return tradingPost;
    }

    public boolean canAccessEdit() {
        return canAccessEdit;
    }

    /**
     * Helper method to safely retrieve the block entity.
     */
    private static BlockEntity getBlockEntity(Inventory playerInventory, BlockPos pos) {
        BlockEntity blockEntity = playerInventory.player.level().getBlockEntity(pos);
        if (blockEntity instanceof TradingPostBlockEntity) {
            return blockEntity;
        }
        CEconomyMain.LOGGER.warn("BulkTradeScreenHandler: Expected a TradingPostBlockEntity at " + pos + " but found ("
                + (blockEntity == null ? "null" : blockEntity.getClass().getSimpleName())
                + "); opening menu with a null trading post");
        return null;
    }
}
