package com.ashley.ceconomy.api.item;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.resources.ResourceLocation;

public class ValuableItem implements Comparable<ValuableItem> {

    private final String itemKey; // The registry name of the item (e.g., "modid:item_name")
    private final long value; // The item's value
    private final boolean walletOutput; // Whether the item can be deposited into a wallet


    public ValuableItem(String itemKey, long value, boolean walletOutput) {
        this.itemKey = itemKey;
        this.value = value;
        this.walletOutput = walletOutput;
    }

    public String getItemKey() {
        return itemKey;
    }

    public Item getItem() {
        if (!itemKey.contains(":")) {
            throw new IllegalArgumentException("Invalid item key format: " + itemKey + ". Expected format: modid:item_name");
        }

        String[] parts = itemKey.split(":", 2);
        ResourceLocation location = ResourceLocation.fromNamespaceAndPath(parts[0], parts[1]);

        Item item = BuiltInRegistries.ITEM.get(location);  // NeoForge registry access

        if (item == null || item == net.minecraft.world.item.Items.AIR) {
            throw new IllegalArgumentException("Item not found in registry: " + itemKey);
        }

        return item;
    }


    public long getValue() {
        return value;
    }

    public boolean canWalletDeposit() {
        return walletOutput;
    }

    @Override
    public int compareTo(ValuableItem other) {
        // Compare by value, then by itemKey for deterministic sorting
        int valueComparison = Long.compare(this.value, other.getValue());
        return valueComparison != 0 ? valueComparison : this.itemKey.compareTo(other.getItemKey());
    }

    @Override
    public String toString() {
        return "{itemKey: " + itemKey + ", value: " + value + ", walletDeposit: " + walletOutput + "}";
    }
}
