package com.ashley.ceconomy.item;

import com.ashley.ceconomy.api.currency.inventory.ICurrencyInventoryItem;
import com.ashley.ceconomy.api.currency.inventory.ItemCurrencyInventory;
import com.ashley.ceconomy.config.CEconomyConfig;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;


public class BankBlockItem extends BlockItem implements ICurrencyInventoryItem {


    public BankBlockItem(Block block, Properties properties) {
        super(block, properties);
    }


    @Override
    public ItemCurrencyInventory getCurrencyInventory(ItemStack stack) {
        // Ensure consistent behavior like the wallet
        return new ItemCurrencyInventory(CEconomyConfig.COMMON.bankCurrencyCapacity.get(), stack);
    }

    @Override
    public boolean showCapacityInTooltip(ItemStack stack) {
        // Optionally return false if capacity shouldn't be displayed
        return true;
    }
}
