package com.ashley.ceconomy.api.trade;

import net.minecraft.resources.ResourceLocation;
import java.util.*;
import java.util.function.Supplier;

public final class TradeMatchRegistry {
    public record Registration(TradeMatchProvider provider, long revision) {}
    private static final Map<ResourceLocation, Registration> providers = new HashMap<>();
    private static final Set<ResourceLocation> conflicts = new HashSet<>();
    private static long revision;
    private TradeMatchRegistry() {}
    public static synchronized void register(ResourceLocation id, TradeMatchProvider provider) {
        Objects.requireNonNull(id); Objects.requireNonNull(provider);
        if (providers.containsKey(id) || conflicts.contains(id)) {
            providers.remove(id); conflicts.add(id); ++revision;
            throw new IllegalStateException("Conflicting trade provider: " + id);
        }
        providers.put(id, new Registration(provider, ++revision));
    }
    /** Build/validate a new immutable provider first; exceptions retain the old registration. */
    public static synchronized void reload(ResourceLocation id, Supplier<TradeMatchProvider> loader) {
        Objects.requireNonNull(id);
        TradeMatchProvider replacement = Objects.requireNonNull(loader.get());
        providers.put(id, new Registration(replacement, ++revision)); conflicts.remove(id);
    }
    public static synchronized Registration get(ResourceLocation id) { return providers.get(id); }
    public static synchronized void unregister(ResourceLocation id) { providers.remove(id); conflicts.remove(id); ++revision; }
}
