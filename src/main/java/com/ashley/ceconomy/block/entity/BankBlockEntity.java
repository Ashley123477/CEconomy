package com.ashley.ceconomy.block.entity;

import com.ashley.ceconomy.api.currency.*;
import com.ashley.ceconomy.api.currency.inventory.BlockCurrencyInventory;
import com.ashley.ceconomy.api.currency.inventory.ICurrencyInventoryBlock;
import com.ashley.ceconomy.api.currency.network.ICurrencyNetworkBank;
import com.ashley.ceconomy.api.general.NBTUtils;
import com.ashley.ceconomy.api.item.ValuableItem;
import com.ashley.ceconomy.api.item.ValuableItemHelper;
import com.ashley.ceconomy.api.security.ISecuredBlock;
import com.ashley.ceconomy.api.security.SecurityHelper;
import com.ashley.ceconomy.api.security.SecurityProfile;
import com.ashley.ceconomy.block.entity.base.CurrencyNetworkBlockEntity;
import com.ashley.ceconomy.config.CEconomyConfig;
import com.ashley.ceconomy.inventory.BankInventory;
import com.ashley.ceconomy.item.WalletItem;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.packet.BankSyncPacket;
import com.ashley.ceconomy.registry.BlockEntityTypeRegistry;
import com.ashley.ceconomy.screen.handler.BankScreenHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

import javax.annotation.Nullable;
import java.util.UUID;

public class BankBlockEntity extends CurrencyNetworkBlockEntity implements ICurrencyNetworkBank, ICurrencyInventoryBlock, BankInventory, MenuProvider, ISecuredBlock {

    private final BlockCurrencyInventory currencyInventory;
    private final SecurityProfile securityProfile = new SecurityProfile(); // Add SecurityProfile here
    public final ItemStackHandler inventory;
    private boolean securityLoaded = false;
    private UUID ownerUUID;

    public static final int WALLET_SLOT = 0;
    public static final int VALUABLE_ITEM_SLOT = 1;
    protected long remainingDeposit = 0; // Amount left to deposit gradually
    protected long coinValuePerItem = 0;

    private boolean profileDirty = false;

    public BankBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.currencyInventory = createCurrencyInventory();
        this.inventory = createItemInventory();
    }

    private boolean preventWalletTransfer = false;

    public BankBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.BANK.get(), pos, state);
        this.currencyInventory = createCurrencyInventory();
        this.inventory = createItemInventory();
    }

    private BlockCurrencyInventory createCurrencyInventory() {
        return new BlockCurrencyInventory(
                CEconomyConfig.COMMON.bankCurrencyCapacity.get(),
                this::notifyInventoryChanged
        );
    }

    private ItemStackHandler createItemInventory() {
        return new ItemStackHandler(2) {
            @Override
            protected void onContentsChanged(int slot) {
                BankBlockEntity.this.notifyInventoryChanged();
            }
        };
    }

    public static void tick(Level level, BlockPos pos, BlockState state, BankBlockEntity bank) {
        if (level.isClientSide) return;

        boolean inventoryChanged = false;

        BlockCurrencyInventory bankCurrencyInv = bank.getCurrencyInventory();
        ItemStack stack = bank.inventory.getStackInSlot(BankBlockEntity.VALUABLE_ITEM_SLOT);

        // Process only the valuable item slot
// Process only the valuable item slot
        if (!stack.isEmpty() && bank.remainingDeposit == 0) {
            // Ensure wallets are skipped
            if (stack.getItem() instanceof WalletItem) {
                if (CEconomyMain.isDebugMode()) {
                    System.out.println("[BankDebug] Skipping wallet in valuable item slot.");
                }
                return; // Skip processing for wallets
            }

            ValuableItem valuableItem = ValuableItemHelper.getItemValue(stack);

            if (valuableItem != null && valuableItem.getValue() > 0) {
                bank.coinValuePerItem = valuableItem.getValue();
                bank.remainingDeposit = stack.getCount();
                inventoryChanged = true;

                if (CEconomyMain.isDebugMode()) {
                    System.out.println("Processing valuable item: " + valuableItem.toString() + ", Total: " + bank.remainingDeposit);
                }
            }
        }

        // Process deposits
        if (bank.remainingDeposit > 0) {
            ItemStack cur = bank.inventory.getStackInSlot(BankBlockEntity.VALUABLE_ITEM_SLOT);
            ValuableItem curValue = ValuableItemHelper.getItemValue(cur);
            if (cur.isEmpty() || cur.getItem() instanceof WalletItem || curValue == null) {
                // The slot no longer holds the valuable item: abort the in-progress deposit.
                // Sync only when a deposit was actually in progress, so the client's displayed
                // deposit state is zeroed instead of going stale (no sync on the paused path).
                if (bank.remainingDeposit != 0) {
                    inventoryChanged = true;
                }
                bank.remainingDeposit = 0;
                bank.coinValuePerItem = 0;
            } else {
                long coinValue = curValue.getValue();
                if (bankCurrencyInv.canDepositCurrency(coinValue)) {
                    bankCurrencyInv.depositCurrency(coinValue);
                    bank.remainingDeposit -= 1;
                    cur.shrink(1);
                    if (cur.isEmpty()) {
                        bank.inventory.setStackInSlot(BankBlockEntity.VALUABLE_ITEM_SLOT, ItemStack.EMPTY);
                    }
                    inventoryChanged = true;
                }
            }
        }

        // Sync inventory changes
        if (inventoryChanged) {
            bank.notifyInventoryChanged();
            level.sendBlockUpdated(pos, state, state, 3);
            BankSyncPacket.sendToClient(bank, bank.getCurrencyInventory().getCurrency(), (int) bank.remainingDeposit);
        }
    }

    public void onPlayerInteract(Player player) {
        if (player.getMainHandItem().getItem() instanceof WalletItem) {
            if (CEconomyMain.isDebugMode()) {
                System.out.println("[BankDebug] Player interacted while holding a wallet. Currency transfer skipped.");
            }
            // Add flag to prevent unintended state updates
            this.preventWalletTransfer = true;
        }
    }

    public void notifyInventoryChanged() {
        setChanged();
    }

    // Setter for remainingDeposit
    public void setRemainingDeposit(int remainingDeposit) {
        this.remainingDeposit = remainingDeposit;
        setChanged();
    }

    public int getRemainingDeposit() {
        return (int) Math.min(Integer.MAX_VALUE, remainingDeposit);
    }

    @Override
    public void loadAdditional(CompoundTag nbt, HolderLookup.Provider provider) {
        super.loadAdditional(nbt, provider);

        // Load inventory data
        if (nbt.contains("Inventory")) {
            inventory.deserializeNBT(provider, nbt.getCompound("Inventory"));
        }

            // Load currency data
            if (nbt.contains("Currency")) {
            currencyInventory.loadCurrency(CurrencyHelper.readFromNBT(nbt));
            }

                // Load security profile data
                if (nbt.contains("Security")) {
                securityProfile.readFromNBT(nbt.getCompound("Security"));
                if (CEconomyMain.isDebugMode()) {
                System.out.println("[DEBUG] Loaded SecurityProfile: OwnerName=" + securityProfile.getOwnerName() + ", OwnerID=" + securityProfile.getOwnerID());
                }

                    // Load owner UUID if present
                    if (nbt.contains("OwnerUUID")) {this.ownerUUID = nbt.getUUID("OwnerUUID");
                }
            }
        }


    @Override
    protected void saveAdditional(CompoundTag nbt, HolderLookup.Provider provider) {
        super.saveAdditional(nbt, provider);

        // Save owner UUID if available
        if (securityProfile.getOwnerID() != null) {
            nbt.putUUID("OwnerUUID", securityProfile.getOwnerID());
        } else {
            nbt.remove("OwnerUUID");
        }

            // Save inventory data
            nbt.put("Inventory", inventory.serializeNBT(provider));

                // Save currency data
                CurrencyHelper.writeToNBT(nbt, currencyInventory.getCurrency());

                // Save security profile
                CompoundTag securityTag = new CompoundTag();
                securityProfile.writeToNBT(securityTag);
                nbt.put("Security", securityTag);

        if (CEconomyMain.isDebugMode()) {
            System.out.println("[DEBUG] Saved SecurityProfile: OwnerName=" + securityProfile.getOwnerName() + ", OwnerID=" + securityProfile.getOwnerID());
        }
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        // Nearby clients only need the owner name. The balance and the slot contents reach the
        // player who opens the bank through BankSyncPacket and the menu's own slot sync.
        CompoundTag tag = super.getUpdateTag(provider);
        tag.remove("Currency");
        tag.remove("OwnerUUID");
        tag.remove("Inventory");
        if (tag.contains("Security")) tag.getCompound("Security").remove("OwnerID");
        return tag;
    }

    @Override
    public BlockCurrencyInventory getCurrencyInventory() {
        return currencyInventory;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.bank");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new BankScreenHandler(id, playerInventory, this);
    }

    //Security

    @Override
    public SecurityProfile getSecurityProfile() {
        return securityProfile;
    }

    @Override
    public void applySecurityProfile(Player player) {
        securityProfile.setOwner(player);
        setChanged(); // Ensure changes are saved
        if (CEconomyMain.isDebugMode()) {
            System.out.println("Applied SecurityProfile for player: " + player.getName().getString());
        }
    }

    public boolean canPlayerAccess(Player player) {
        return SecurityHelper.canAccess(player, this);
    }
}
