package com.ashley.ceconomy.registry;

import com.ashley.ceconomy.api.item.ValuableItem;
import com.ashley.ceconomy.main.CEconomyMain;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.nio.charset.StandardCharsets;

public class ValuableItemReloadListener extends SimplePreparableReloadListener<List<ValuableItem>> {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().serializeNulls().disableHtmlEscaping().create();
    public static final int MAX_ITEMS = 4096;
    private record Catalog(List<ValuableItem> items, Map<String, ValuableItem> byKey) {}
    private static volatile Catalog catalog = new Catalog(List.of(), Map.of());

    public static List<ValuableItem> getValuableItems() {
        return catalog.items();
    }

    public static void setValuableItems(List<ValuableItem> list) {
        if (list == null || list.size() > MAX_ITEMS) throw new IllegalArgumentException("Invalid valuable item catalog size");
        Map<String, ValuableItem> byKey = new HashMap<>();
        for (ValuableItem item : list) {
            if (item == null || item.getItemKey() == null || item.getItemKey().length() > 100
                    || item.getValue() <= 0) throw new IllegalArgumentException("Valuable items require an item ID and positive value");
            item.getItem(); // Validate registry IDs before publishing anything.
            if (byKey.putIfAbsent(item.getItemKey(), item) != null)
                throw new IllegalArgumentException("Duplicate valuable item: " + item.getItemKey());
        }
        List<ValuableItem> sorted = new ArrayList<>(list);
        Collections.sort(sorted);
        catalog = new Catalog(List.copyOf(sorted), Map.copyOf(byKey));
    }

    public static ValuableItem getValuableItemByKey(String itemKey) {
        return itemKey == null ? null : catalog.byKey().get(itemKey);
    }

    @Override
    protected List<ValuableItem> prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
        List<ValuableItem> items = new ArrayList<>();
        TypeToken<List<ValuableItem>> typeToken = new TypeToken<>() {};

        // Iterate over resources in the "valuable" folder
        resourceManager.listResources("valuable", path -> path.getPath().endsWith(".json")).forEach((id, resourceSupplier) -> {
            try (InputStream stream = resourceSupplier.open();
                 BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {

                // Deserialize JSON into ValuableItem list
                List<ValuableItem> loadedItems = GSON.fromJson(reader, typeToken.getType());
                items.addAll(loadedItems);

            } catch (Exception e) {
                throw new IllegalArgumentException("Rejected valuable item resource: " + id, e);
            }
        });

        return items;
    }

    @Override
    protected void apply(List<ValuableItem> loadedItems, ResourceManager resourceManager, ProfilerFiller profiler) {
        setValuableItems(loadedItems);

        CEconomyMain.LOGGER.info("Collected Valuable Items: " + getValuableItems());
    }
}
