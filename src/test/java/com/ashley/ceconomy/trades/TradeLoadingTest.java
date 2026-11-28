package com.ashley.ceconomy.trades;

import com.google.gson.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.core.BlockPos;
import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class TradeLoadingTest {
    static HolderLookup.Provider registries;
    @BeforeAll static void setup() {
        TestSupport.ensureBootstrapped();
        OptionalTradeItemAdapters.register(namespace -> true);
        FixtureTradeAdapters.register();
        registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }
    @TempDir Path directory;

    @Test void addonRegistrationConvertsExplicitFieldsAndRejectsUnavailableAdapters() throws Exception {
        var unsupported = TagParser.parseTag("{ModProgress:7}");
        IllegalArgumentException absent = assertThrows(IllegalArgumentException.class,
                () -> LegacyTradeItem.convert("testmissing:item", unsupported, 0));
        assertTrue(absent.getMessage().contains("adapter"));
        TradeItemConverters.registerLegacy("testaddon", (item, legacy, components, depth) -> {
            if (!legacy.contains("ModProgress", Tag.TAG_INT)) throw new IllegalArgumentException("ModProgress must be an int");
            CompoundTag custom = new CompoundTag(); custom.put("progress", legacy.get("ModProgress").copy());
            components.put("minecraft:custom_data", custom); legacy.remove("ModProgress");
        });
        var converted = LegacyTradeItem.convert("testaddon:item", unsupported, 0);
        assertEquals(7, converted.getCompound("components").getCompound("minecraft:custom_data").getInt("progress"));
        assertThrows(IllegalStateException.class, () -> TradeItemConverters.registerLegacy("testaddon", (i, l, c, d) -> {}));
    }
    static TradeRow row(String name, String item, boolean buy, boolean dynamic, long start, long end, double vary, double stable) {
        return new TradeRow(name, buy, true, item, 1, dynamic, start, end, vary, stable);
    }
    static TradeRow simple(String name) { return row(name, "minecraft:stone", false, false, 50, 50, 0, 0); }

    static String snapshot() throws Exception {
        try (var input = TradeLoadingTest.class.getResourceAsStream("/trades/owned-all-sheet.json")) {
            assertNotNull(input); return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test void actualOwnedSheetHas317TradesAndExplicitFinalRowDefaults() throws Exception {
        var rows = TradeDocument.sheetJson(snapshot());
        assertEquals(317, rows.size());
        var last = rows.getLast();
        assertEquals("buy_single_mrclean", last.tradeName());
        assertFalse(last.dynamicPrice());
        assertEquals(0, last.priceStableRate());
        assertEquals(rows, TradeDocument.local(TradeDocument.normalized(rows)));
    }

    @Test void actualPublicCsvMatchesAll317ConnectorRows() throws Exception {
        try (var input = getClass().getResourceAsStream("/trades/owned-all-sheet.csv")) {
            assertNotNull(input);
            assertEquals(TradeDocument.sheetJson(snapshot()), TradeDocument.csv(new String(input.readAllBytes(), StandardCharsets.UTF_8)));
        }
    }

    @Test void all96ActualLegacyPayloadsConvertWithoutDroppingFields() throws Exception {
        int converted = 0, albums = 0, models = 0;
        for (TradeRow row : TradeDocument.sheetJson(snapshot())) {
            int brace = row.stackForSale().indexOf('{');
            if (brace < 0) continue;
            String id = row.stackForSale().substring(0, brace);
            CompoundTag source = TagParser.parseTag(row.stackForSale().substring(brace));
            CompoundTag modern = LegacyTradeItem.convert(id, source, 0);
            if (source.contains("tag")) source = source.getCompound("tag");
            assertEquals(id, modern.getString("id"), row.tradeName());
            assertEquals(1, modern.getInt("count"), row.tradeName());
            assertFalse(modern.contains("tag"), row.tradeName());
            CompoundTag components = modern.getCompound("components");
            if (id.equals("etched:album_cover")) {
                albums++;
                CompoundTag album = components.getCompound("etched:album_cover");
                ListTag records = album.getList("items", Tag.TAG_COMPOUND);
                assertEquals(source.getList("Records", Tag.TAG_COMPOUND).size(), records.size(), row.tradeName());
                for (int i = 0; i < records.size(); i++) assertRecord(source.getList("Records", 10).getCompound(i), records.getCompound(i), row.tradeName());
                assertRecord(source.getCompound("CoverRecord"), album.getCompound("coverStack"), row.tradeName());
            } else if (id.equals("hostilenetworks:data_model")) {
                models++;
                assertEquals(source.getCompound("data_model").getString("id"), components.getString("hostilenetworks:data_model"));
                assertEquals(source.getCompound("data_model").getInt("data"), components.getInt("hostilenetworks:data"));
            }
            converted++;
        }
        assertEquals(96, converted); assertEquals(31, albums); assertEquals(28, models);
    }

    static void assertRecord(CompoundTag legacy, CompoundTag modern, String name) {
        CompoundTag old = legacy.getCompound("tag"), components = modern.getCompound("components");
        CompoundTag music = components.getList("etched:music", 10).getCompound(0);
        assertEquals(old.getCompound("Music").getString("Url"), music.getString("Url"), name);
        assertEquals(old.getCompound("Music").getString("Author"), music.getString("Author"), name);
        assertTrue(music.contains("Title"), name);
        assertEquals(old.getInt("DiscColor"), components.getCompound("etched:disc_appearance").getInt("discColor"), name);
        assertEquals(old.getCompound("LabelColor").getInt("Primary"), components.getCompound("etched:disc_appearance").getInt("labelPrimaryColor"), name);
        assertEquals(old.getCompound("LabelColor").getInt("Secondary"), components.getCompound("etched:disc_appearance").getInt("labelSecondaryColor"), name);
        if (old.getCompound("display").contains("Name")) assertTrue(components.contains("minecraft:custom_name"), name);
    }

    @Test void vanillaNameLoreEnchantmentsDamageAndUnbreakableConvert() throws Exception {
        CompoundTag converted = LegacyTradeItem.convert("minecraft:diamond_sword", TagParser.parseTag(
                "{display:{Name:'{\"text\":\"Evidence\",\"italic\":false}',Lore:['{\"text\":\"Keep me\",\"color\":\"gold\"}']},Enchantments:[{id:\"minecraft:sharpness\",lvl:3s}],Damage:7,Unbreakable:1b,RepairCost:2}"), 0);
        CompoundTag c = converted.getCompound("components");
        assertEquals(7, c.getInt("minecraft:damage"));
        assertEquals(2, c.getInt("minecraft:repair_cost"));
        assertTrue(c.contains("minecraft:unbreakable"));
        assertTrue(c.getString("minecraft:custom_name").contains("Evidence"));
        assertTrue(c.getList("minecraft:lore", 8).getString(0).contains("Keep me"));
        assertEquals(3, c.getCompound("minecraft:enchantments").getCompound("levels").getInt("minecraft:sharpness"));
    }

    @Test void modernComponentsAreAcceptedWithoutLegacyReconversion() {
        ItemStack stack = LegacyTradeItem.parse("modern", "minecraft:stone[minecraft:custom_name='{\"text\":\"Modern\"}']", registries);
        assertEquals("Modern", stack.getHoverName().getString());
        String saved = stack.save(registries).toString();
        ItemStack reparsed = LegacyTradeItem.parse("modern", saved, registries);
        assertTrue(ItemStack.matches(stack, reparsed));
    }

    @Test void unsupportedAndMissingItemsIdentifyExactTradeAndDoNotReturnDefaults() {
        var unknown = assertThrows(IllegalArgumentException.class, () -> LegacyTradeItem.parse("bad_music",
                "minecraft:stone{NeverSupported:1}", registries));
        assertTrue(unknown.getMessage().contains("bad_music"));
        assertTrue(unknown.getMessage().contains("NeverSupported"));
        assertThrows(IllegalArgumentException.class, () -> LegacyTradeItem.parse("missing_item", "absent:missing", registries));
        assertThrows(IllegalArgumentException.class, () -> LegacyTradeItem.parse("air_trade", "minecraft:air", registries));
        assertThrows(IllegalArgumentException.class, () -> LegacyTradeItem.parse("empty_name",
                "minecraft:stone{display:{Name:'not JSON'}}", registries));
    }

    @Test void malformedNestedAlbumAndModelProgressAreRejected() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> LegacyTradeItem.convert("etched:album_cover",
                TagParser.parseTag("{Records:[{id:\"etched:etched_music_disc\",Count:0b}]}"), 0));
        assertThrows(IllegalArgumentException.class, () -> LegacyTradeItem.convert("hostilenetworks:data_model",
                TagParser.parseTag("{data_model:{id:\"hostilenetworks:zombie\",data:-1}}"), 0));
        var c = LegacyTradeItem.convert("hostilenetworks:data_model",
                TagParser.parseTag("{data_model:{id:\"hostilenetworks:zombie\",data:123,iterations:456}}"), 0).getCompound("components");
        assertEquals(123, c.getInt("hostilenetworks:data")); assertEquals(456, c.getInt("hostilenetworks:iterations"));
    }

    @Test void duplicateKeysAndInvalidNumbersRejectEntireDocument() {
        String json = TradeDocument.normalized(List.of(simple("a")));
        assertThrows(IllegalArgumentException.class, () -> TradeDocument.local(json.replace("50", "0.5")));
        assertThrows(IllegalArgumentException.class, () -> TradeDocument.local("{\"a\":{},\"a\":{}}"));
        assertThrows(IllegalArgumentException.class, () -> TradeDocument.local(json.replace("\"amount\": 1", "\"amount\": 0")));
        assertThrows(IllegalArgumentException.class, () -> TradeDocument.local(json.replace("\"priceVaryRate\": 0.0", "\"priceVaryRate\": \"NaN\"")));
        assertThrows(IllegalArgumentException.class, () -> TradeDocument.sheetJson(new Gson().toJson(List.of(
                TradeDocument.COLUMNS, List.of("a", false, true, "minecraft:stone", 1, false, 1, 1, 0, 0),
                List.of("a", false, true, "minecraft:stone", 1, false, 1, 1, 0, 0)))));
    }

    @Test void csvHandlesQuotedCommasNewlinesAndTruncation() {
        assertEquals(List.of(List.of("a", "b,c", "d\"e"), List.of("f", "line\nnext", "")),
                TradeDocument.csvRows("a,\"b,c\",\"d\"\"e\"\r\nf,\"line\nnext\","));
        assertThrows(IllegalArgumentException.class, () -> TradeDocument.csvRows("a,\"unterminated"));
        assertThrows(IllegalArgumentException.class, () -> TradeDocument.csvRows("a,\"closed\"oops"));
        assertThrows(IllegalArgumentException.class, () -> TradeDocument.csv("<html>Login</html>"));
        assertEquals(List.of(), TradeDocument.local("{}"));
    }

    @Test void dynamicPricesVaryPerSetAndRecoverExactlyOncePerMinute() {
        DynamicTradePrice price = new DynamicTradePrice();
        price.configure(row("buy", "minecraft:stone", true, true, 100, 90, 0.25, 0.5));
        assertEquals(299, price.bulkPrice(3));
        assertEquals(100, price.current());
        price.traded(3);
        assertEquals(99.25, price.current());
        for (int i = 0; i < 1199; i++) assertFalse(price.tick());
        assertTrue(price.tick()); assertEquals(99.75, price.current());
        price.traded(1000); assertEquals(90, price.current());
        DynamicTradePrice sell = new DynamicTradePrice();
        sell.configure(row("sell", "minecraft:stone", false, true, 100, 102, 1, 0.25));
        assertEquals(405, sell.bulkPrice(4)); sell.traded(4); assertEquals(102, sell.current());
    }

    @Test void savesAndOrdinaryReloadPreserveFractionalPriceAndMinuteProgress() {
        TradeRow row = row("buy", "minecraft:stone", true, true, 100, 90, 0.25, 0.5);
        DynamicTradePrice price = new DynamicTradePrice(); price.configure(row); price.traded(3);
        for (int i = 0; i < 845; i++) price.tick();
        CompoundTag tag = new CompoundTag(); price.save(tag);
        DynamicTradePrice restored = new DynamicTradePrice(); restored.load(tag, true, 0); restored.configure(row);
        assertEquals(99.25, restored.current()); assertEquals(845, restored.recoveryTicks());
        for (int i = 0; i < 355; i++) restored.tick();
        assertEquals(99.75, restored.current());
        restored.configure(row); assertEquals(99.75, restored.current());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    TradingPostBlockEntity post() {
        // A vanilla type supplies the metadata identity in a plain JVM; actual CEconomy
        // type registration is covered separately by server GameTests.
        BlockEntityType<TradingPostBlockEntity> type = (BlockEntityType) BlockEntityType.CHEST;
        return new TradingPostBlockEntity(type, BlockPos.ZERO, Blocks.CHEST.defaultBlockState());
    }

    @Test void fileKeyPersistsNativelyAndRemovedTradeKeepsStockAndBlock() {
        TradingPostBlockEntity post = post(); post.setFileKey("linked");
        TradeRow row = row("linked", "minecraft:stone", false, true, 100, 110, 0.25, 0.5);
        post.applyDefinition(new TradeCatalog.Definition(row, new ItemStack(Items.STONE)));
        post.getInventory().setStackInSlot(4, new ItemStack(Items.DIAMOND, 7));
        post.onSuccessfulTrade(3);
        CompoundTag saved = post.saveWithoutMetadata(registries);
        assertEquals("linked", saved.getString("FileKey"));
        TradingPostBlockEntity restored = post(); restored.loadWithComponents(saved, registries);
        assertEquals("linked", restored.getFileKey()); assertEquals(100.75, restored.getPriceState().current());
        restored.applyDefinition(null);
        assertFalse(restored.isTradeValid()); assertFalse(restored.isRemoved());
        assertEquals(7, restored.getInventory().getStackInSlot(4).getCount());
        assertEquals(Items.DIAMOND, restored.getInventory().getStackInSlot(4).getItem());
        restored.applyDefinition(new TradeCatalog.Definition(row, new ItemStack(Items.STONE)));
        assertTrue(restored.isTradeValid()); assertEquals(100.75, restored.getPriceState().current());
    }

    @Test void failedReloadRetainsDefinitionsAndLastValidCacheAcrossRestart() throws Exception {
        TradeCatalog catalog = new TradeCatalog();
        List<TradeRow> valid = List.of(simple("kept"));
        var initial = TradeCatalog.validate(valid, registries); catalog.commit(initial);
        Path cache = directory.resolve("ceconomy/Trades.last-valid.json");
        TradeCache.write(cache, valid); String bytes = Files.readString(cache);
        List<TradeRow> bad = List.of(simple("new"), row("broken", "absent:missing", false, false, 1, 1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> TradeCatalog.validate(bad, registries));
        assertEquals(Set.of("kept"), catalog.definitions().keySet());
        assertEquals(bytes, Files.readString(cache));
        assertThrows(IllegalArgumentException.class, () -> TradeDocument.csv("<html>403 login</html>"));
        TradeCatalog restarted = new TradeCatalog();
        restarted.commit(TradeCatalog.validate(TradeDocument.local(TradeCache.read(cache)), registries));
        assertEquals(Set.of("kept"), restarted.definitions().keySet());
    }
}
