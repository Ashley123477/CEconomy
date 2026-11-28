package com.ashley.ceconomy.api.security;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.UUID;

public interface ISecuredBlock {

    SecurityProfile getSecurityProfile();

    /**
     * Applies a new security profile to the block based on the player.
     *
     * @param player the player who owns the security profile.
     */
    void applySecurityProfile(Player player);

    /**
     * Transfers this block to an owner supplied by an optional integration.
     * Implementations with legacy duplicate owner fields may override this.
     */
    default void setSecurityOwner(UUID ownerID, String ownerName) {
        getSecurityProfile().setOwner(ownerID, ownerName);
        if (this instanceof BlockEntity blockEntity) {
            blockEntity.setChanged();
            if (blockEntity.getLevel() != null) {
                blockEntity.getLevel().sendBlockUpdated(
                        blockEntity.getBlockPos(), blockEntity.getBlockState(), blockEntity.getBlockState(), 3);
            }
        }
    }
}
