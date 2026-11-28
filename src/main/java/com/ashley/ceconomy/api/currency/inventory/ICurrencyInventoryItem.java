package com.ashley.ceconomy.api.currency.inventory;


import net.minecraft.world.item.ItemStack;

public interface ICurrencyInventoryItem extends ICurrencyInventory {

    ItemCurrencyInventory getCurrencyInventory(ItemStack stack);
    boolean showCapacityInTooltip(ItemStack stack);
}