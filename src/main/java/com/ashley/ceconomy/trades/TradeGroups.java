package com.ashley.ceconomy.trades;

import net.minecraft.core.component.DataComponentMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import java.util.*;

/** Exact item/component identity, independent of each location's offer and stock. */
public final class TradeGroups {
    private TradeGroups() {}
    private record ItemKey(Item item, DataComponentMap components) {}

    public record Group(List<TradeDirectory.Entry> locations) {
        public Group { locations = List.copyOf(locations); }
        public ItemStack stack() { return locations.getFirst().stack(); }
    }

    public static List<Group> group(List<TradeDirectory.Entry> entries) {
        Map<ItemKey, List<TradeDirectory.Entry>> grouped = new LinkedHashMap<>();
        for (var entry : entries) {
            var stack = entry.stack();
            grouped.computeIfAbsent(new ItemKey(stack.getItem(), stack.getComponents()), key -> new ArrayList<>()).add(entry);
        }
        return grouped.values().stream().map(Group::new).toList();
    }
}
