package com.ashley.ceconomy.api.item;

import net.minecraft.world.item.ItemStack;

public interface IPlaceInCurrencyContainer {

    boolean consumeInCurrencyContainer(ItemStack stack);
}