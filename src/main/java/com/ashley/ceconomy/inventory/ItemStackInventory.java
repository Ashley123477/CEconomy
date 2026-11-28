package com.ashley.ceconomy.inventory;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.INBTSerializable;
import net.neoforged.neoforge.items.ItemStackHandler;

public class ItemStackInventory extends ItemStackHandler implements INBTSerializable<CompoundTag> {

    private final ItemStack stack;
    private final Player player;
    private static final DataComponentType<CompoundTag> INVENTORY_COMPONENT = new DataComponentType.Builder<CompoundTag>()
            .persistent(CompoundTag.CODEC)  // Use the codec for CompoundTag
            .build();

    public ItemStackInventory(ItemStack stack, int size, Player player) {
        super(size);
        this.stack = stack;
        this.player = player;

        // Check if the ItemStack has the inventory data component
        CompoundTag inventoryTag = stack.getOrDefault(INVENTORY_COMPONENT, new CompoundTag());
        if (!inventoryTag.isEmpty()) {
            // Get registry provider from the player's level and pass it to deserializeNBT
            HolderLookup.Provider provider = player.level().registryAccess();
            deserializeNBT(provider, inventoryTag);
        }
    }

    @Override
    protected void onContentsChanged(int slot) {
        super.onContentsChanged(slot);

        if (player != null && player.level() != null) {
            HolderLookup.Provider provider = player.level().registryAccess();
            stack.set(INVENTORY_COMPONENT, serializeNBT(provider));
        }
    }



    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        return super.serializeNBT(provider);
    }


    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        super.deserializeNBT(provider, tag);
    }

}
