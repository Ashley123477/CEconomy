package com.ashley.ceconomy.trades;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.ComponentSerialization;
import java.net.URI;
import java.util.*;
import java.util.function.Predicate;
import static com.ashley.ceconomy.trades.LegacyTradeItem.*;

/** Optional NBT-only adapters. Registered only when the corresponding mod is installed. */
public final class OptionalTradeItemAdapters {
    private static final List<String> PATTERNS = List.of("flat", "cross", "eye", "parallel", "star", "gold");
    private OptionalTradeItemAdapters() {}
    public static void register(Predicate<String> installed) {
        for (String namespace : List.of("etched", "hostilenetworks", "playingcards", "patchouli")) {
            if (!installed.test(namespace)) continue;
            TradeItemConverters.registerLegacy(namespace, (item, legacy, additions, depth) -> convert(item.toString(), legacy, additions, depth));
            List<String> components = switch (namespace) {
                case "etched" -> List.of("etched:music", "etched:album_cover");
                case "hostilenetworks" -> List.of("hostilenetworks:data", "hostilenetworks:iterations");
                default -> List.of();
            };
            for (String component : components) TradeItemConverters.registerComponentValidator(ResourceLocation.parse(component),
                    (value, depth) -> validateModernComponent(component, value, depth));
        }
    }
    private static void convert(String id, CompoundTag legacy, CompoundTag additions, int depth) {
        if (id.startsWith("etched:")) etched(legacy, additions, depth);
        if (id.equals("hostilenetworks:data_model") && legacy.contains("data_model")) {
            CompoundTag model = compound(legacy, "data_model");
            only(model, Set.of("id", "data", "iterations"), "data_model");
            String modelId = string(model, "id");
            ResourceLocation.parse(modelId);
            additions.putString("hostilenetworks:data_model", modelId);
            if (model.contains("data")) additions.putInt("hostilenetworks:data", nonnegativeInt(model, "data"));
            if (model.contains("iterations")) additions.putInt("hostilenetworks:iterations", nonnegativeInt(model, "iterations"));
            legacy.remove("data_model");
        }
        if (id.startsWith("playingcards:")) {
            for (var entry : Map.of("SkinID", "skin_id", "OwnerID", "owner_id", "OwnerName", "owner_name",
                    "DeckID", "deck_id", "Value", "value", "Covered", "covered").entrySet()) {
                String old = entry.getKey();
                if (!legacy.contains(old)) continue;
                Tag value = legacy.get(old);
                if (old.endsWith("ID") && !old.equals("SkinID")) {
                    require(legacy, old, Tag.TAG_INT_ARRAY);
                    if (legacy.getIntArray(old).length != 4) throw new IllegalArgumentException(old + " must be a UUID int array");
                } else if (old.equals("OwnerName")) require(legacy, old, Tag.TAG_STRING);
                else {
                    require(legacy, old, Tag.TAG_ANY_NUMERIC);
                    int number = legacy.getInt(old);
                    if (old.equals("SkinID") && (number < 0 || number > 2)) throw new IllegalArgumentException("SkinID must be 0, 1 or 2");
                    if (number < Byte.MIN_VALUE || number > Byte.MAX_VALUE) throw new IllegalArgumentException(old + " outside byte range");
                    value = ByteTag.valueOf((byte) number);
                }
                additions.put("playingcards:" + entry.getValue(), value.copy()); legacy.remove(old);
            }
        }
        if (id.equals("patchouli:guide_book") && legacy.contains("patchouli:book")) {
            String book = string(legacy, "patchouli:book"); ResourceLocation.parse(book);
            additions.putString("patchouli:book", book); legacy.remove("patchouli:book");
        }
    }

    private static void validateModernComponent(String name, Tag value, int depth) {
        if (name.equals("etched:music")) {
            if (!(value instanceof ListTag tracks) || tracks.isEmpty()) throw new IllegalArgumentException("etched:music requires tracks");
            for (Tag entry : tracks) {
                if (!(entry instanceof CompoundTag track)) throw new IllegalArgumentException("etched:music tracks must be compounds");
                only(track, Set.of("Url", "Author", "Title"), "etched:music");
                validMusicUrl(string(track, "Url"));
                if (track.contains("Author")) string(track, "Author");
                if (track.contains("Title")) ComponentSerialization.CODEC.parse(NbtOps.INSTANCE, track.get("Title")).getOrThrow();
            }
        } else if (name.equals("etched:album_cover")) {
            if (!(value instanceof CompoundTag album)) throw new IllegalArgumentException("etched:album_cover must be a compound");
            only(album, Set.of("items", "coverStack"), "etched:album_cover");
            require(album, "items", Tag.TAG_LIST); require(album, "coverStack", Tag.TAG_COMPOUND);
            ListTag items = (ListTag) album.get("items");
            if (items.size() > 9) throw new IllegalArgumentException("Etched album has more than nine records");
            for (Tag item : items) {
                if (!(item instanceof CompoundTag stack)) throw new IllegalArgumentException("Album items must be compounds");
                if (stack.isEmpty()) continue; // Explicit empty slots are valid in the modern OPTIONAL_CODEC.
                only(stack, Set.of("id", "count", "components"), "album item");
                validateRegistered(stack, depth + 1);
            }
            CompoundTag cover = album.getCompound("coverStack");
            if (!cover.isEmpty()) {
                only(cover, Set.of("id", "count", "components"), "album cover item"); validateRegistered(cover, depth + 1);
            }
        } else if (name.equals("hostilenetworks:data") || name.equals("hostilenetworks:iterations")) {
            CompoundTag wrapper = new CompoundTag(); wrapper.put(name, value); nonnegativeInt(wrapper, name);
        }
    }

    private static void etched(CompoundTag legacy, CompoundTag components, int depth) {
        if (legacy.contains("Music")) {
            Tag music = legacy.get("Music");
            ListTag tracks = new ListTag();
            if (music instanceof CompoundTag single) tracks.add(track(single));
            else if (music instanceof ListTag list) {
                if (list.isEmpty()) throw new IllegalArgumentException("Music is empty");
                for (Tag value : list) {
                    if (!(value instanceof CompoundTag track)) throw new IllegalArgumentException("Music must contain track compounds");
                    tracks.add(track(track));
                }
            } else throw new IllegalArgumentException("Music must be a compound or list");
            components.put("etched:music", tracks); legacy.remove("Music");
        }
        if (legacy.contains("DiscColor") || legacy.contains("LabelColor") || legacy.contains("Pattern")) {
            int pattern = legacy.contains("Pattern") ? nonnegativeInt(legacy, "Pattern") : 0;
            if (pattern >= PATTERNS.size()) throw new IllegalArgumentException("Unsupported Etched Pattern: " + pattern);
            CompoundTag appearance = new CompoundTag();
            appearance.putString("pattern", PATTERNS.get(pattern));
            appearance.putInt("discColor", legacy.contains("DiscColor") ? color(legacy, "DiscColor") : 5329233);
            CompoundTag label = legacy.contains("LabelColor") ? compound(legacy, "LabelColor") : new CompoundTag();
            only(label, Set.of("Primary", "Secondary"), "LabelColor");
            appearance.putInt("labelPrimaryColor", label.contains("Primary") ? color(label, "Primary") : 16777215);
            appearance.putInt("labelSecondaryColor", label.contains("Secondary") ? color(label, "Secondary") : 16777215);
            components.put("etched:disc_appearance", appearance);
            legacy.remove("DiscColor"); legacy.remove("LabelColor"); legacy.remove("Pattern");
        }
        if (legacy.contains("Records") || legacy.contains("CoverRecord")) {
            CompoundTag album = new CompoundTag(); ListTag items = new ListTag();
            if (legacy.contains("Records")) {
                require(legacy, "Records", Tag.TAG_LIST);
                ListTag records = (ListTag) legacy.get("Records");
                if (records.size() > 9) throw new IllegalArgumentException("Etched album has more than nine records");
                for (Tag record : records) {
                    if (!(record instanceof CompoundTag stack)) throw new IllegalArgumentException("Records must contain item compounds");
                    items.add(legacyStack(stack, depth + 1));
                }
            }
            album.put("items", items);
            album.put("coverStack", legacy.contains("CoverRecord") ? legacyStack(compound(legacy, "CoverRecord"), depth + 1) : new CompoundTag());
            components.put("etched:album_cover", album); legacy.remove("Records"); legacy.remove("CoverRecord");
        }
    }

    private static CompoundTag track(CompoundTag original) {
        only(original, Set.of("Url", "Author", "Title"), "Music");
        String url = string(original, "Url");
        validMusicUrl(url);
        CompoundTag track = new CompoundTag(); track.putString("Url", url);
        if (original.contains("Author")) track.putString("Author", string(original, "Author"));
        if (original.contains("Title")) track.put("Title", textComponent(string(original, "Title")));
        return track;
    }

    private static void validMusicUrl(String url) {
        try {
            URI uri = URI.create(url);
            boolean web = Set.of("http", "https").contains(uri.getScheme()) && uri.getHost() != null;
            boolean local = url.matches("[a-z0-9_.-]+:[a-z0-9_./-]+");
            if (!web && !local) throw new IllegalArgumentException();
        } catch (RuntimeException e) { throw new IllegalArgumentException("Music.Url is not a valid HTTP(S) URL or sound ID: " + url); }
    }

}
