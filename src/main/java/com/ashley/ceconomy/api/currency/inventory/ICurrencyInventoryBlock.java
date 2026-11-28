package com.ashley.ceconomy.api.currency.inventory;

import net.minecraft.world.level.block.entity.BlockEntity;

public interface ICurrencyInventoryBlock extends ICurrencyInventory {

    BlockCurrencyInventory getCurrencyInventory();

    default void setChanged() {
        if (this instanceof BlockEntity blockEntity) {
            blockEntity.setChanged();
        }
    }
}