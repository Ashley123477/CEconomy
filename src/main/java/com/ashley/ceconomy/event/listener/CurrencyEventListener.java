package com.ashley.ceconomy.event.listener;

import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.api.currency.inventory.ICurrencyInventoryBlock;
import com.ashley.ceconomy.api.currency.inventory.ICurrencyInventoryItem;
import com.ashley.ceconomy.api.currency.inventory.ItemCurrencyInventory;
import com.ashley.ceconomy.api.item.ValuableItem;
import com.ashley.ceconomy.api.item.ValuableItemHelper;
import com.ashley.ceconomy.block.entity.BankBlockEntity;
import com.ashley.ceconomy.main.CEconomyMain;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public class CurrencyEventListener {

    /**
     * Initializes the event listener.
     */
    public static void init() {
        NeoForge.EVENT_BUS.register(new CurrencyEventListener());
    }

    // Cancellable break events must never emit drops. BankBlock owns successful removal.

    // Right-clicking a currency block with a wallet used to add the wallet's balance to the block
    // without removing it from the wallet, minting money. Deposits go through the bank screen only.

    /**
     * Adds currency tooltips to currency items.
     */
    @SubscribeEvent
    public void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        Item item = stack.getItem();

        if (item instanceof ICurrencyInventoryItem currencyItem) {
            ItemCurrencyInventory currencyInv = currencyItem.getCurrencyInventory(stack);
            CurrencyHelper.addCurrencyLore(event.getToolTip(),"currency", currencyInv.getCurrency(), currencyItem.showCapacityInTooltip(stack) ? currencyInv.getCurrencyCapacity() : 0);
        }

        ValuableItem value = ValuableItemHelper.getItemValue(item);

        if (value != null) {
            CurrencyHelper.addCurrencyLore(event.getToolTip(), "value", value.getValue());
            if (stack.getCount() > 1) {
                CurrencyHelper.addCurrencyLore(event.getToolTip(), "total", stack.getCount() * value.getValue());
            }
        }
    }
}
