package com.ashley.ceconomy.api.item;

import com.ashley.ceconomy.registry.ValuableItemReloadListener;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.ArrayList;
import java.util.List;

public class ValuableItemHelper {

    public static ValuableItem getItemValue(ItemStack stack) {
        return getItemValue(stack.getItem());
    }

    public static boolean isValuable(ItemStack stack) {
        return getItemValue(stack) != null && getItemValue(stack).getValue() > 0;
    }

    public static ValuableItem getValuableItemByKey(String itemKey) {
        return ValuableItemReloadListener.getValuableItemByKey(itemKey);
    }

    public static ValuableItem getItemValue(Item item) {

        return getValuableItemByKey(BuiltInRegistries.ITEM.getKey(item).toString());
    }

    /** Empty catalogs and stale selection indices have no output. */
    public static ItemStack walletOutputStack(List<ValuableItem> outputs, int index) {
        if (index < 0 || index >= outputs.size()) return ItemStack.EMPTY;
        return outputs.get(index).getItem().getDefaultInstance();
    }

    public static ArrayList<ValuableItem> getWalletOutputItemList() {
        ArrayList<ValuableItem> list = new ArrayList<>(ValuableItemReloadListener.getValuableItems());
        list.removeIf(valuableItem -> !valuableItem.canWalletDeposit() || valuableItem.getValue() <= 0);
        return list;
    }
}
