package com.ashley.ceconomy.api.trade;

import net.minecraft.core.component.DataComponents;
import java.util.*;

/** Example addon provider using vanilla custom names; never enabled automatically. */
public final class NamedItemPriceProvider implements TradeMatchProvider {
    private final Map<String, Long> prices;
    public NamedItemPriceProvider(Map<String, Long> prices) {
        for (long price : prices.values()) if (price <= 0 || price > com.ashley.ceconomy.trades.TradeRow.MAX_PRICE)
            throw new IllegalArgumentException("Invalid unit price");
        this.prices = Map.copyOf(prices);
    }
    @Override public Offer quote(Context context, List<Candidate> candidates, int requestedItems) {
        List<Selection> selections = new ArrayList<>();
        int remaining = requestedItems;
        for (Candidate candidate : candidates) {
            var stack = candidate.stack();
            var name = stack.get(DataComponents.CUSTOM_NAME);
            Long price = prices.get(name == null ? "" : name.getString());
            if (price == null || remaining == 0) continue;
            int count = Math.min(remaining, stack.getCount());
            selections.add(new Selection(candidate.slot(), count, price)); remaining -= count;
        }
        return new Offer(selections, "Matched items");
    }
}
