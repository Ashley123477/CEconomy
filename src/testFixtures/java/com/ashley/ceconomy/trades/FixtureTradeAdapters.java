package com.ashley.ceconomy.trades;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Server-specific loot-box adapter used only by fixtures; never included in CEconomy's jar. */
public final class FixtureTradeAdapters {
    private FixtureTradeAdapters() {}
    public static void register() {
        TradeItemConverters.registerLegacy("calemicrime", (item, legacy, components, depth) -> {
            if (!item.getPath().equals("loot_box") || !legacy.contains("Pool")) return;
            if (!legacy.contains("Pool", Tag.TAG_STRING)) throw new IllegalArgumentException("Pool must be a string");
            CompoundTag custom = new CompoundTag(); custom.put("Pool", legacy.get("Pool").copy());
            components.put("minecraft:custom_data", custom); legacy.remove("Pool");
        });
    }
}
