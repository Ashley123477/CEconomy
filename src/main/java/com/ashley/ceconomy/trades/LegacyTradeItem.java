package com.ashley.ceconomy.trades;

import com.mojang.brigadier.StringReader;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.item.ItemStack;
import java.net.URI;
import java.util.*;

/**
 * Vanilla data goes through Mojang's item fixer only after mod data has been extracted.
 * Mod adapters are based on the installed 1.21.1 jars, not vanilla DFU assumptions.
 */
public final class LegacyTradeItem {
    private static final Set<String> VANILLA = Set.of("display", "Damage", "RepairCost", "Unbreakable", "HideFlags",
            "CustomModelData", "Enchantments", "StoredEnchantments", "CanDestroy", "CanPlaceOn", "AttributeModifiers",
            "BlockEntityTag", "EntityTag", "Potion", "CustomPotionEffects", "CustomPotionColor",
            "pages", "title", "author", "generation", "resolved", "Trim", "SkullOwner",
            "Charged", "ChargedProjectiles", "Fireworks", "Explosion", "BucketVariantTag",
            "map", "LodestonePos", "LodestoneDimension", "LodestoneTracked", "Recipes");
    private LegacyTradeItem() {}

    public static ItemStack parse(String tradeName, String text, HolderLookup.Provider registries) {
        try {
            text = text.trim();
            ItemStack stack;
            if (text.startsWith("{")) {
                CompoundTag tag = TagParser.parseTag(text);
                if (tag.contains("tag") || tag.contains("Count")) tag = legacyStack(tag, 0);
                stack = decode(tag, registries);
            } else {
                int brace = text.indexOf('{'), bracket = text.indexOf('[');
                if (brace >= 0 && (bracket < 0 || brace < bracket)) {
                    String id = text.substring(0, brace).trim();
                    CompoundTag tag = TagParser.parseTag(text.substring(brace));
                    stack = decode(convert(id, tag, 0), registries);
                } else {
                    validateModernSyntax(text);
                    StringReader reader = new StringReader(text);
                    ItemParser.ItemResult parsed = new ItemParser(registries).parse(reader);
                    if (reader.canRead()) throw new IllegalArgumentException("Trailing item syntax at " + reader.getCursor());
                    stack = new ItemStack(parsed.item(), 1, parsed.components());
                }
            }
            if (stack.isEmpty()) throw new IllegalArgumentException("Item must not be air/empty");
            if (stack.getCount() != 1) throw new IllegalArgumentException("stackForSale must specify count 1; use amount for trade quantity");
            return stack;
        } catch (Exception e) {
            throw new IllegalArgumentException("tradeName '" + tradeName + "': stackForSale: " + e.getMessage(), e);
        }
    }

    private static ItemStack decode(CompoundTag tag, HolderLookup.Provider registries) {
        only(tag, Set.of("id", "count", "components"), "modern item stack");
        validateRegistered(tag);
        return ItemStack.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag).getOrThrow(
                message -> new IllegalArgumentException("Invalid item components: " + message));
    }

    static void validateRegistered(CompoundTag tag) {
        validateRegistered(tag, 0);
    }

    static void validateRegistered(CompoundTag tag, int depth) {
        if (depth > 16) throw new IllegalArgumentException("Nested item data exceeds 16 levels");
        ResourceLocation id = ResourceLocation.parse(tag.getString("id"));
        if (!BuiltInRegistries.ITEM.containsKey(id) || id.equals(ResourceLocation.withDefaultNamespace("air")))
            throw new IllegalArgumentException("Unregistered/empty item ID: " + id);
        if (tag.contains("components")) require(tag, "components", Tag.TAG_COMPOUND);
        CompoundTag components = tag.getCompound("components");
        for (String key : components.getAllKeys()) {
            String name = key.startsWith("!") ? key.substring(1) : key;
            if (!BuiltInRegistries.DATA_COMPONENT_TYPE.containsKey(ResourceLocation.parse(name)))
                throw new IllegalArgumentException("Unregistered component: " + name + " (required mod not installed?)");
            if (!key.startsWith("!")) validateModernComponent(name, components.get(key), depth);
        }
    }

    private static void validateModernSyntax(String text) throws Exception {
        StringReader reader = new StringReader(text);
        ResourceLocation.read(reader);
        if (!reader.canRead() || reader.peek() != '[') return;
        reader.skip();
        while (reader.canRead() && reader.peek() != ']') {
            reader.skipWhitespace();
            boolean removed = reader.canRead() && reader.peek() == '!';
            if (removed) reader.skip();
            String component = ResourceLocation.read(reader).toString();
            reader.skipWhitespace();
            if (!removed) {
                reader.expect('='); reader.skipWhitespace();
                validateModernComponent(component, new TagParser(reader).readValue());
            }
            reader.skipWhitespace();
            if (reader.canRead() && reader.peek() == ',') reader.skip();
            else break;
        }
    }

    private static void validateModernComponent(String name, Tag value) {
        validateModernComponent(name, value, 0);
    }

    private static void validateModernComponent(String name, Tag value, int depth) {
        TradeItemConverters.validate(name, value, depth);
    }

    /** Public for fixture tests; does not require optional mods to be loaded to examine the result. */
    public static CompoundTag convert(String id, CompoundTag source, int depth) {
        if (depth > 16) throw new IllegalArgumentException("Nested item data exceeds 16 levels");
        ResourceLocation.parse(id);
        // Accept an embedded complete legacy ItemStack after the item ID.
        if (source.contains("id") || source.contains("Count") || source.contains("tag")) {
            if (!id.equals(source.getString("id"))) throw new IllegalArgumentException("Embedded item ID does not match " + id);
            return legacyStack(source, depth);
        }
        CompoundTag legacy = source.copy(), additions = new CompoundTag();
        if (legacy.contains("Name")) {
            require(legacy, "Name", Tag.TAG_STRING);
            CompoundTag display = legacy.getCompound("display").copy();
            if (display.contains("Name")) throw new IllegalArgumentException("Both Name and display.Name are present");
            display.put("Name", legacy.get("Name").copy());
            legacy.remove("Name"); legacy.put("display", display);
        }
        TradeItemConverters.convert(ResourceLocation.parse(id), legacy, additions, depth);
        for (String key : legacy.getAllKeys()) if (!VANILLA.contains(key))
            throw new IllegalArgumentException("Unsupported legacy data " + id + "." + key +
                    "; install/register a compatible legacy trade adapter or use modern components");
        validateVanilla(legacy);
        CompoundTag wrapper = new CompoundTag(); wrapper.putString("id", id); wrapper.putByte("Count", (byte) 1);
        if (!legacy.isEmpty()) wrapper.put("tag", legacy);
        CompoundTag converted = (CompoundTag) DataFixers.getDataFixer().update(References.ITEM_STACK,
                new Dynamic<>(NbtOps.INSTANCE, wrapper), 2975,
                SharedConstants.getCurrentVersion().getDataVersion().getVersion()).getValue();
        if (converted.contains("tag") || converted.contains("Count"))
            throw new IllegalArgumentException("Vanilla item data fixer did not produce modern components");
        if (!converted.getString("id").equals(id))
            throw new IllegalArgumentException("Data fixer changed item ID " + id + " to " + converted.getString("id"));
        CompoundTag components = converted.getCompound("components").copy();
        if (!components.getCompound("minecraft:custom_data").isEmpty())
            throw new IllegalArgumentException("Unsupported vanilla data after conversion: " + components.getCompound("minecraft:custom_data").getAllKeys());
        for (String key : additions.getAllKeys()) {
            if (components.contains(key)) throw new IllegalArgumentException("Component collision: " + key);
            components.put(key, additions.get(key).copy());
        }
        converted.put("components", components);
        return converted;
    }

    private static void validateVanilla(CompoundTag tag) {
        for (String key : List.of("Damage", "RepairCost", "HideFlags", "generation"))
            if (tag.contains(key)) nonnegativeInt(tag, key);
        if (tag.contains("HideFlags") && tag.getInt("HideFlags") > 255)
            throw new IllegalArgumentException("HideFlags must be 0..255");
        for (String key : List.of("Unbreakable", "resolved", "Charged", "LodestoneTracked"))
            if (tag.contains(key) && nonnegativeInt(tag, key) > 1)
                throw new IllegalArgumentException(key + " must be 0 or 1");
        for (String key : List.of("BlockEntityTag", "EntityTag", "Fireworks", "Explosion", "Trim", "LodestonePos"))
            if (tag.contains(key)) require(tag, key, Tag.TAG_COMPOUND);
        for (String key : List.of("AttributeModifiers", "CustomPotionEffects", "pages", "ChargedProjectiles", "CanDestroy", "CanPlaceOn", "Recipes"))
            if (tag.contains(key)) require(tag, key, Tag.TAG_LIST);
        for (String key : List.of("Potion", "title", "author", "LodestoneDimension"))
            if (tag.contains(key)) require(tag, key, Tag.TAG_STRING);
        rejectNestedModItems(tag, 0);
        if (tag.contains("display")) {
            CompoundTag display = compound(tag, "display");
            only(display, Set.of("Name", "Lore", "color", "MapColor"), "display");
            if (display.contains("Name")) textComponent(string(display, "Name"));
            if (display.contains("Lore")) {
                require(display, "Lore", Tag.TAG_LIST);
                ListTag lore = display.getList("Lore", Tag.TAG_STRING);
                if (lore.size() != ((ListTag) display.get("Lore")).size()) throw new IllegalArgumentException("Lore must contain JSON strings");
                for (Tag line : lore) textComponent(line.getAsString());
            }
        }
        for (String key : List.of("Enchantments", "StoredEnchantments")) if (tag.contains(key)) {
            require(tag, key, Tag.TAG_LIST);
            for (Tag entry : (ListTag) tag.get(key)) {
                if (!(entry instanceof CompoundTag enchantment)) throw new IllegalArgumentException(key + " must contain compounds");
                only(enchantment, Set.of("id", "lvl"), key);
                ResourceLocation.parse(string(enchantment, "id"));
                int level = nonnegativeInt(enchantment, "lvl");
                if (level < 1 || level > 255) throw new IllegalArgumentException(key + " lvl must be 1..255");
            }
        }
    }

    private static void rejectNestedModItems(Tag value, int depth) {
        if (depth > 16) throw new IllegalArgumentException("Nested item data exceeds 16 levels");
        if (value instanceof CompoundTag compound) {
            if (compound.contains("id", Tag.TAG_STRING) && compound.contains("tag") &&
                    !ResourceLocation.parse(compound.getString("id")).getNamespace().equals("minecraft"))
                throw new IllegalArgumentException("Legacy nested mod item " + compound.getString("id") +
                        " in vanilla container data is unsupported; supply modern components");
            for (String key : compound.getAllKeys()) rejectNestedModItems(compound.get(key), depth + 1);
        } else if (value instanceof ListTag list) {
            for (Tag child : list) rejectNestedModItems(child, depth + 1);
        }
    }

    public static CompoundTag legacyStack(CompoundTag stack, int depth) {
        if (stack.contains("components") || stack.contains("count")) {
            only(stack, Set.of("id", "count", "components"), "modern nested stack");
            return stack.copy();
        }
        only(stack, Set.of("id", "Count", "tag"), "nested stack");
        String id = string(stack, "id");
        require(stack, "Count", Tag.TAG_ANY_NUMERIC);
        int count = stack.getInt("Count");
        if (count < 1 || count > 99) throw new IllegalArgumentException("Nested item Count must be 1..99");
        CompoundTag modern = convert(id, stack.contains("tag") ? compound(stack, "tag") : new CompoundTag(), depth);
        modern.putInt("count", count);
        return modern;
    }

    static Tag textComponent(String json) {
        Component component = ComponentSerialization.CODEC.parse(JsonOps.INSTANCE, TradeDocument.strictJson(json)).getOrThrow(
                message -> new IllegalArgumentException("Invalid text JSON: " + message));
        return ComponentSerialization.CODEC.encodeStart(NbtOps.INSTANCE, component).getOrThrow();
    }

    static void only(CompoundTag tag, Set<String> supported, String context) {
        for (String key : tag.getAllKeys()) if (!supported.contains(key))
            throw new IllegalArgumentException("Unsupported data " + context + "." + key);
    }
    static void require(CompoundTag tag, String key, int type) {
        if (!tag.contains(key, type)) throw new IllegalArgumentException(key + " is missing or has the wrong NBT type");
    }
    static CompoundTag compound(CompoundTag tag, String key) { require(tag, key, Tag.TAG_COMPOUND); return tag.getCompound(key); }
    static String string(CompoundTag tag, String key) { require(tag, key, Tag.TAG_STRING); return tag.getString(key); }
    static int nonnegativeInt(CompoundTag tag, String key) {
        require(tag, key, Tag.TAG_ANY_NUMERIC);
        double value = ((NumericTag) tag.get(key)).getAsDouble();
        if (!Double.isFinite(value) || value < 0 || value > Integer.MAX_VALUE || value != Math.rint(value))
            throw new IllegalArgumentException(key + " must be a nonnegative integer");
        return (int) value;
    }
    static int color(CompoundTag tag, String key) {
        int value = nonnegativeInt(tag, key);
        if (value > 0xFFFFFF) throw new IllegalArgumentException(key + " must be an RGB integer");
        return value;
    }
}
