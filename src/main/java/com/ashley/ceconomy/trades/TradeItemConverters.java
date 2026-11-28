package com.ashley.ceconomy.trades;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Optional addons register adapters during mod construction, before any server loads trades. */
public final class TradeItemConverters {
    @FunctionalInterface public interface LegacyConverter {
        /** Consume recognized legacy fields and put their modern components into components. */
        void convert(ResourceLocation item, CompoundTag legacy, CompoundTag components, int depth);
    }
    @FunctionalInterface public interface ComponentValidator {
        /** Additional validation for a registered codec that would otherwise accept lossy defaults. */
        void validate(Tag value, int depth);
    }
    private static final Map<String, LegacyConverter> LEGACY = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, ComponentValidator> MODERN = new ConcurrentHashMap<>();
    private TradeItemConverters() {}

    public static void registerLegacy(String namespace, LegacyConverter converter) {
        ResourceLocation.fromNamespaceAndPath(namespace, "adapter");
        if (LEGACY.putIfAbsent(namespace, java.util.Objects.requireNonNull(converter)) != null)
            throw new IllegalStateException("Legacy trade converter already registered for " + namespace);
    }
    public static void registerComponentValidator(ResourceLocation component, ComponentValidator validator) {
        if (MODERN.putIfAbsent(component, java.util.Objects.requireNonNull(validator)) != null)
            throw new IllegalStateException("Trade component validator already registered for " + component);
    }
    static void convert(ResourceLocation item, CompoundTag legacy, CompoundTag components, int depth) {
        LegacyConverter adapter = LEGACY.get(item.getNamespace());
        if (adapter != null) adapter.convert(item, legacy, components, depth);
    }
    static void validate(String component, Tag value, int depth) {
        ComponentValidator validator = MODERN.get(ResourceLocation.parse(component));
        if (validator != null) validator.validate(value, depth);
    }
}
