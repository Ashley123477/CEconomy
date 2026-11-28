package com.ashley.ceconomy.block.entity;

import com.ashley.ceconomy.api.location.Location;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.api.security.SecurityProfile;
import com.ashley.ceconomy.block.entity.base.CurrencyNetworkBlockEntity;
import com.ashley.ceconomy.config.CEconomyConfig;
import com.ashley.ceconomy.inventory.ImplementedInventory;
import com.ashley.ceconomy.packet.TradingPostBroadcastS2CPacket;
import com.ashley.ceconomy.registry.BlockEntityTypeRegistry;
import com.ashley.ceconomy.registry.PacketRegistry;
import com.ashley.ceconomy.trades.DynamicTradePrice;
import com.ashley.ceconomy.trades.TradeCatalog;
import com.ashley.ceconomy.trades.TradeManager;
import com.ashley.ceconomy.api.trade.TradeMatchBinding;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.AbstractList;
import java.util.List;
import java.util.UUID;

public class TradingPostBlockEntity extends CurrencyNetworkBlockEntity implements ImplementedInventory {

    private final ItemStackHandler inventory = new ItemStackHandler(27) {
        @Override
        protected void onContentsChanged(int slot) {
            TradingPostBlockEntity.this.setChanged();
        }
    };
    private final List<ItemStack> inventoryView = new AbstractList<>() {
        @Override
        public ItemStack get(int index) {
            return inventory.getStackInSlot(index);
        }

        @Override
        public ItemStack set(int index, ItemStack stack) {
            ItemStack previous = inventory.getStackInSlot(index);
            inventory.setStackInSlot(index, stack);
            return previous;
        }

        @Override
        public int size() {
            return inventory.getSlots();
        }
    };
    private final SecurityProfile securityProfile = new SecurityProfile();
    private UUID ownerUUID;

    private ItemStack tradeStack = ItemStack.EMPTY;

    private long tradePrice = 0;
    private String fileKey = "";
    private TradeMatchBinding matchBinding;
    private boolean invalidMatchBinding;
    private boolean definitionEnabled = true;
    private final DynamicTradePrice priceState = new DynamicTradePrice();
    private int tradeAmount = 1;

    private boolean buyMode = false;
    private boolean hiddenFromFind = false;
    private boolean adminMode = false;

    private int broadcastDelayTicks = 0;

    public TradingPostBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public TradingPostBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.TRADING_POST.get(), pos, state);
    }

    public boolean isTradeValid() {
        return !invalidMatchBinding && definitionEnabled && !tradeStack.isEmpty() && tradeAmount > 0;
    }


    public void sync() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public static void tick(Level level, BlockPos pos, BlockState state, TradingPostBlockEntity tradingPost) {
        if (!level.isClientSide && tradingPost.isTradeValid() && tradingPost.priceState.dynamic()) {
            boolean changed = tradingPost.priceState.tick();
            // Persist fractional price and minute progress: mark the chunk dirty only, without
            // the comparator neighbour update the static setChanged also performs.
            level.blockEntityChanged(pos);
            if (changed) tradingPost.setChanged();
        }
        if (tradingPost.broadcastDelayTicks > 0) {
            tradingPost.broadcastDelayTicks--;
        }
    }

    public boolean isOwner(Player player) {
        return ownerUUID != null && ownerUUID.equals(player.getUUID());
    }

    public void setOwner(UUID ownerUUID) {
        this.ownerUUID = ownerUUID;
        this.securityProfile.setOwnerID(ownerUUID);
        setChanged();
    }

    @Override
    public void setSecurityOwner(UUID ownerID, String ownerName) {
        this.ownerUUID = ownerID;
        this.securityProfile.setOwner(ownerID, ownerName);
        setChanged();
        sync();
    }


    @Override
    public SecurityProfile getSecurityProfile() {
        return securityProfile;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (level instanceof ServerLevel serverLevel && !isRemoved()) {
            com.ashley.ceconomy.trades.TradeDirectory.get(serverLevel.getServer()).update(this);
        }
    }

    public boolean isHiddenFromFind() { return hiddenFromFind; }

    public void setHiddenFromFind(boolean hidden) {
        hiddenFromFind = hidden;
        setChanged();
        sync();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        CompoundTag tag = super.getUpdateTag(provider);
        tag.put("Inventory", inventory.serializeNBT(provider));  // Pass provider
        // Server-only bookkeeping the client never reads.
        tag.remove("FileKey");
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider provider) {
        if (tag.contains("Inventory")) {
            inventory.deserializeNBT(provider, tag.getCompound("Inventory"));  // Pass provider
        }
        super.handleUpdateTag(tag, provider);
    }

    @Override
    public int getContainerSize() {
        return inventory.getSlots();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        // Add custom logic if needed, otherwise allow all items by default
        return true;
    }

    /**
     * Hoppers and other automation have no player to check ownership against, so stock may
     * only leave a trading post through a trade or its owner's menu.
     */
    @Override
    public boolean canTakeItem(net.minecraft.world.Container target, int slot, ItemStack stack) {
        return false;
    }

    /** Automation-facing handler: insertion as before, extraction always refused. */
    public net.neoforged.neoforge.items.IItemHandler getAutomationItemHandler() {
        return new com.ashley.ceconomy.inventory.InsertOnlyItemHandler(asItemHandler());
    }

    @Override
    public boolean isEmpty() {
        for (int i = 0; i < getContainerSize(); i++) {
            if (!getItem(i).isEmpty()) {
                return false;
            }
        }
        return true;
    }


    @Override
    public void setItem(int slot, ItemStack stack) {
        inventory.setStackInSlot(slot, stack);
    }

    @Override
    public ItemStack getItem(int slot) {
        return inventory.getStackInSlot(slot);
    }

    /*
        NBT METHODS
     */

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        securityProfile.readFromNBT(tag);

        this.ownerUUID = securityProfile.getOwnerID();

        inventory.deserializeNBT(provider, tag.getCompound("Inventory"));


        tradeAmount = tag.getInt("TradeAmount");
        tradeStack = tag.contains("TradeStack")
                ? ItemStack.parseOptional(provider, tag.getCompound("TradeStack"))
                : ItemStack.EMPTY;

        tradePrice = tag.getLong("TradePrice");
        buyMode = tag.getBoolean("BuyMode");
        hiddenFromFind = tag.getBoolean("HiddenFromFind");
        adminMode = tag.getBoolean("AdminMode");
        broadcastDelayTicks = tag.getInt("BroadcastDelay");
        fileKey = tag.getString("FileKey");
        matchBinding = null; invalidMatchBinding = false;
        if (tag.contains("MatchBinding")) {
            try { matchBinding = TradeMatchBinding.load(tag.getCompound("MatchBinding")); }
            catch (RuntimeException error) { invalidMatchBinding = true; }
        }
        definitionEnabled = !tag.contains("TradeDefinitionEnabled") || tag.getBoolean("TradeDefinitionEnabled");
        priceState.load(tag, buyMode, tradePrice);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        securityProfile.writeToNBT(tag);

        if (ownerUUID != null) {
            tag.putUUID("OwnerID", ownerUUID); // Save the UUID properly
        }

        tag.put("Inventory", inventory.serializeNBT(provider));
        // ItemStack.save throws for ItemStack.EMPTY in 1.21. Trading posts start
        // without a selected trade, so persist the optional representation.
        tag.put("TradeStack", tradeStack.saveOptional(provider));
        tag.putLong("TradePrice", getTradePrice());
        tag.putInt("TradeAmount", tradeAmount);
        tag.putBoolean("AdminMode", adminMode);
        tag.putBoolean("BuyMode", buyMode);
        tag.putBoolean("HiddenFromFind", hiddenFromFind);
        tag.putInt("BroadcastDelay", broadcastDelayTicks);
        tag.putString("FileKey", fileKey);
        if (matchBinding != null) tag.put("MatchBinding", matchBinding.save());
        else if (invalidMatchBinding) tag.put("MatchBinding", new CompoundTag());
        tag.putBoolean("TradeDefinitionEnabled", definitionEnabled);
        priceState.save(tag);
    }

    /*
        GETTER & SETTER METHODS
     */

    public ItemStack getTradeStack() {
        return tradeStack;
    }


    public void setTradeStack(ItemStack tradeStack) {
        if (CEconomyMain.isDebugMode()) {
            System.out.println("setTradeStack() called. Current: " + this.tradeStack + ", New: " + tradeStack);
        }

        // Ensure both empty and non-empty stacks are properly updated
        if (!ItemStack.matches(this.tradeStack, tradeStack)) {
            this.tradeStack = tradeStack == null ? ItemStack.EMPTY : tradeStack.copy();
            if (CEconomyMain.isDebugMode()) {
                System.out.println("Trade stack updated to: " + this.tradeStack);
            }

            setChanged();
        } else {
            if (CEconomyMain.isDebugMode()) {
                System.out.println("setTradeStack() - No change detected, skipping update.");
            }
        }
    }

    /** Builds the same current-price message that is sent to players. */
    public String getBroadcastMessage() {
        String ownerName = isAdminMode() ? "The Server" : getSecurityProfile().getOwnerName();
        if (matchBinding != null) return ownerName + " is buying " + tradeStack.getHoverName().getString()
                + " — request a quote for matching items";
        String action = isBuyMode() ? "is buying" : "is selling";
        return String.format("%s %s x%d %s for %s", ownerName, action, tradeAmount,
                tradeStack.getHoverName().getString(), CurrencyHelper.formatCurrency(getTradePrice(), true).getString());
    }

    public void triggerBroadcast() {
        if (!CEconomyConfig.COMMON.tradingPostBroadcast.get()) return;
        if (broadcastDelayTicks <= 0) {
            TradingPostBroadcastS2CPacket.sendToAll(getBroadcastMessage());
            setBroadcastDelayTicks(CEconomyConfig.COMMON.tradingPostBroadcastDelayTicks.get());
            sync(); // Sync state to clients
        }
    }



    public long getTradePrice() {
        return priceState.price();
    }

    public long getBulkTradePrice(int sets) { return priceState.bulkPrice(sets); }

    public String getFileKey() { return fileKey; }

    public TradeMatchBinding getMatchBinding() { return matchBinding; }

    /** Server-side configuration entry point. Addons must enforce operator/ownership authorization. */
    public void setMatchBinding(TradeMatchBinding binding) {
        if (level != null && level.isClientSide) throw new IllegalStateException("Server configuration required");
        matchBinding = binding; invalidMatchBinding = false; setChanged(); sync();
    }

    public DynamicTradePrice getPriceState() { return priceState; }

    public void setFileKey(String key) {
        if (key == null || (!key.isEmpty() && !key.matches("[A-Za-z0-9_.:-]{1,256}")))
            throw new IllegalArgumentException("Invalid FileKey");
        if (!fileKey.equals(key)) {
            if (key.isEmpty()) priceState.setFixed(getTradePrice());
            else priceState.reset();
            fileKey = key;
            definitionEnabled = key.isEmpty();
            setChanged();
            if (level instanceof ServerLevel serverLevel) TradeManager.get(serverLevel.getServer()).attach(this);
        }
    }

    public void applyDefinition(TradeCatalog.Definition definition) {
        if (fileKey.isEmpty()) return;
        // Removing a key disables the offer. Inventory, ownership and the block remain intact.
        definitionEnabled = definition != null;
        if (definition != null) {
            tradeStack = definition.stack();
            var row = definition.row();
            buyMode = row.buyMode(); adminMode = row.adminMode(); tradeAmount = row.amount();
            priceState.configure(row);
        }
        setChanged();
    }

    public void onSuccessfulTrade(int amount) {
        if (tradeAmount > 0) priceState.traded(amount / tradeAmount);
        setChanged();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel serverLevel) {
            com.ashley.ceconomy.trades.TradeDirectory.get(serverLevel.getServer()).update(this);
        }
        if (level instanceof ServerLevel serverLevel) TradeManager.get(serverLevel.getServer()).attach(this);
    }

    @Override
    public void setRemoved() {
        if (level instanceof ServerLevel serverLevel) TradeManager.get(serverLevel.getServer()).detach(this);
        super.setRemoved();
    }

    public void setTradePrice(long tradePrice) {
        if (getTradePrice() != tradePrice || priceState.dynamic()) {
            this.tradePrice = tradePrice;
            priceState.setFixed(tradePrice);
            setChanged();
        }
    }

    public int getTradeAmount() {
        return tradeAmount;
    }

    public void setTradeAmount(int tradeAmount) {
        if (this.tradeAmount != tradeAmount) {
            this.tradeAmount = tradeAmount;
            setChanged();
        }
    }

    public boolean isBuyMode() {
        return buyMode;
    }

    public void setBuyMode(boolean buyMode) {
        if (this.buyMode != buyMode) {
            this.buyMode = buyMode;
            setChanged();
        }
    }

    public boolean isAdminMode() {
        return adminMode;
    }

    public void setAdminMode(boolean adminMode) {
        if (this.adminMode != adminMode) {
            this.adminMode = adminMode;
            setChanged();
        }
    }

    public int getBroadcastDelayTicks() {
        return broadcastDelayTicks;
    }

    public void setBroadcastDelayTicks(int broadcastDelayTicks) {
        if (this.broadcastDelayTicks != broadcastDelayTicks) {
            this.broadcastDelayTicks = broadcastDelayTicks;
            setChanged();
        }
    }

    /*
        BASE METHODS
     */

    public ItemStackHandler getInventory() {
        return inventory;
    }

    public Location getLocation() {
        return new Location(level, worldPosition);
    }

    @Override
    public List<ItemStack> getItems() {
        return inventoryView;
    }
}
