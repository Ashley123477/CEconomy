package com.ashley.ceconomy.trades;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import java.util.*;

/** Validation builds a separate snapshot. Only commit() changes the active definitions. */
public final class TradeCatalog {
    public record Definition(TradeRow row, ItemStack stack) {
        public Definition { stack = stack.copy(); }
        @Override public ItemStack stack() { return stack.copy(); }
    }
    private Map<String, Definition> definitions = Map.of();
    private boolean ready;
    public boolean ready() { return ready; }
    public Map<String, Definition> definitions() { return definitions; }

    public static Map<String, Definition> validate(List<TradeRow> rows, HolderLookup.Provider registries) {
        Map<String, Definition> candidate = new LinkedHashMap<>();
        List<String> errors = new ArrayList<>();
        for (TradeRow row : rows) {
            try {
                if (candidate.containsKey(row.tradeName()))
                    throw new IllegalArgumentException("tradeName '" + row.tradeName() + "': duplicate key");
                candidate.put(row.tradeName(), new Definition(row,
                        LegacyTradeItem.parse(row.tradeName(), row.stackForSale(), registries)));
            } catch (IllegalArgumentException e) { errors.add(e.getMessage()); }
        }
        if (!errors.isEmpty()) throw new IllegalArgumentException("Rejected entire trade reload (" + errors.size() +
                " invalid trades):\n" + String.join("\n", errors.subList(0, Math.min(25, errors.size()))) +
                (errors.size() > 25 ? "\nFurther errors omitted; fix these and reload." : ""));
        return Collections.unmodifiableMap(candidate);
    }

    public void commit(Map<String, Definition> validated) {
        definitions = Map.copyOf(validated); ready = true;
    }
}
