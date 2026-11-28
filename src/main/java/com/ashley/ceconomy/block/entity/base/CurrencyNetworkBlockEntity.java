package com.ashley.ceconomy.block.entity.base;

import com.ashley.ceconomy.api.currency.network.ICurrencyNetwork;
import com.ashley.ceconomy.api.security.ISecuredBlock;
import com.ashley.ceconomy.api.security.SecurityProfile;
import com.ashley.ceconomy.main.CEconomyMain;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

public class CurrencyNetworkBlockEntity extends BlockEntity implements ISecuredBlock, ICurrencyNetwork {

    private final SecurityProfile securityProfile = new SecurityProfile();

    public CurrencyNetworkBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public SecurityProfile getSecurityProfile() {
        return securityProfile;
    }

    @Override
    public Direction[] getConnectedDirections() {
        return new Direction[]{Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
    }


    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        securityProfile.readFromNBT(tag);

        if (CEconomyMain.isDebugMode()) {
            System.out.println("[DEBUG] Loaded SecurityProfile from NBT: " + securityProfile.getOwnerName());
        }
    }


    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);  // Call the superclass method with the updated signature
        securityProfile.writeToNBT(tag);      // Write your custom data to NBT

        if (CEconomyMain.isDebugMode()) {
            System.out.println("[DEBUG] Saved SecurityProfile to NBT: " + securityProfile.getOwnerName());
        }
    }


    @Override
    public void setChanged() {
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
        super.setChanged();
    }

    public void applySecurityProfile(Player player) {
        if (player != null) {
            getSecurityProfile().setOwner(player);
            if (CEconomyMain.isDebugMode()) {
                System.out.println("[DEBUG] Assigned SecurityProfile to player: " + player.getName().getString());
            }
            setChanged();
        } else if (CEconomyMain.isDebugMode()) {
            System.out.println("[DEBUG] Player is null. SecurityProfile not assigned.");
        }
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        // Sent to every client tracking the chunk: keep the owner name for display, drop the owner UUID.
        CompoundTag tag = saveWithoutMetadata(provider);
        tag.remove("OwnerID");
        return tag;
    }
}
