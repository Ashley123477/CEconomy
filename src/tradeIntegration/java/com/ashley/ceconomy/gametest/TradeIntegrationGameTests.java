package com.ashley.ceconomy.gametest;

import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.ceconomy.registry.BlockRegistry;
import com.ashley.ceconomy.trades.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import com.ashley.ceconomy.main.CEconomyMain;
import java.nio.file.*;
import java.util.*;

@PrefixGameTestTemplate(false)
@net.neoforged.fml.common.EventBusSubscriber(modid = "ceconomy", bus = net.neoforged.fml.common.EventBusSubscriber.Bus.MOD)
public final class TradeIntegrationGameTests {
    private TradeIntegrationGameTests() {}
    @net.neoforged.bus.api.SubscribeEvent
    public static void register(net.neoforged.neoforge.event.RegisterGameTestsEvent event) {
        if (!Boolean.getBoolean("ceconomy.tradeTests")) return;
        boolean vendors = Boolean.getBoolean("ceconomy.vendorTradeTests");
        if (vendors) FixtureTradeAdapters.register();
        Set<String> vendorMethods = Set.of("installedVendorComponentsRoundTrip", "malformedModernEtchedTrackNeverBecomesDefault",
                "modelIterationsAndCustomLootDataSurviveRealCodecs");
        for (var method : TradeIntegrationGameTests.class.getDeclaredMethods())
            if (method.isAnnotationPresent(GameTest.class) && (vendors || !vendorMethods.contains(method.getName())) &&
                    (!vendors || !method.getName().equals("standaloneDefaultsAndVanillaTrading")))
                event.register(method);
    }
    private static List<TradeRow> rows() throws Exception {
        return TradeDocument.sheetJson(Files.readString(Path.of(System.getProperty("ceconomy.tradeFixture"))));
    }

    @GameTest(templateNamespace = "ceconomy", template = "trade_test_empty")
    public static void finderRetainsHiddenPostsWithoutExposingPublicLocations(GameTestHelper helper) throws Exception {
        helper.setBlock(BlockPos.ZERO, BlockRegistry.TRADING_POST.get());
        var post = (TradingPostBlockEntity) helper.getBlockEntity(BlockPos.ZERO);
        post.setTradeStack(new ItemStack(Items.DIAMOND));
        var directory = new TradeDirectory();
        var server = helper.getLevel().getServer();
        directory.update(post);
        helper.assertValueEqual(directory.searchGroups(server, "", 0).size(), 1, "Visible offer missing");
        post.setHiddenFromFind(true);
        directory.update(post);
        helper.assertTrue(directory.search(server, "", 0).isEmpty(), "Hidden offer leaked into public search");
        helper.assertTrue(directory.searchGroups(server, "", 0).isEmpty(), "Hidden item leaked into public groups");
        helper.assertValueEqual(directory.searchGroups(server, "diamond", 0, true).size(), 1, "Creative search missed hidden item");
        helper.assertTrue(directory.searchGroups(server, "diamond", 2, true).isEmpty(), "Creative search ignored offer mode");
        var saved = directory.save(new CompoundTag(), helper.getLevel().registryAccess());
        var row = saved.getList("Entries", 10).getCompound(0);
        var distant = new BlockPos(29000000, 64, 29000000);
        row.putLong("Pos", distant.asLong());
        var visible = row.copy();
        visible.putLong("Pos", distant.offset(1, 0, 0).asLong());
        visible.remove("Hidden"); // Older directory rows remain public.
        saved.getList("Entries", 10).add(visible);
        var load = TradeDirectory.class.getDeclaredMethod("load", CompoundTag.class, net.minecraft.core.HolderLookup.Provider.class);
        load.setAccessible(true);
        var restored = (TradeDirectory) load.invoke(null, saved, helper.getLevel().registryAccess());
        helper.assertValueEqual(restored.search(server, "", 0).size(), 1, "Hidden status lost on reload");
        helper.assertValueEqual(restored.search(server, "", 0, true).size(), 2, "Hidden offer lost on reload");
        helper.assertValueEqual(restored.searchGroups(server, "", 0).getFirst().locations().size(), 1, "Hidden location leaked into shared item group");
        helper.assertValueEqual(restored.searchGroups(server, "", 0, true).getFirst().locations().size(), 2, "Creative group missed hidden location");
        helper.assertFalse(helper.getLevel().hasChunkAt(distant), "Hidden search loaded distant terrain");
        post.setHiddenFromFind(false);
        directory.update(post);
        helper.assertValueEqual(directory.searchGroups(server, "", 0).size(), 1, "Unhiding did not invalidate public groups");
        post.setTradeStack(ItemStack.EMPTY);
        directory.update(post);
        helper.assertTrue(directory.searchGroups(server, "", 0, true).isEmpty(), "Invalid offer remained in Creative search");
        helper.succeed();
    }

    @GameTest(templateNamespace = "ceconomy", template = "trade_test_empty")
    public static void finderStockPersistsWithoutLoadingDistantChunks(GameTestHelper helper) throws Exception {
        helper.setBlock(BlockPos.ZERO, BlockRegistry.TRADING_POST.get());
        var post = (TradingPostBlockEntity) helper.getBlockEntity(BlockPos.ZERO);
        post.setTradeStack(new ItemStack(Items.DIAMOND));
        post.setItem(0, new ItemStack(Items.DIAMOND, 12));
        post.setItem(1, new ItemStack(Items.DIRT, 64));
        var directory = new TradeDirectory();
        directory.update(post);
        var server = helper.getLevel().getServer();
        var entry = directory.search(server, "minecraft:diamond", 0).getFirst();
        helper.assertTrue(entry.loaded(), "Loaded post marked stale");
        helper.assertValueEqual(entry.stock(), 12, "Stock includes unrelated items");
        post.getInventory().extractItem(0, 5, false);
        directory.update(post);
        helper.assertValueEqual(directory.search(server, "minecraft:diamond", 0).getFirst().stock(), 7,
                "Refresh missed inventory change");
        var saved = directory.save(new CompoundTag(), helper.getLevel().registryAccess());
        var row = saved.getList("Entries", 10).getCompound(0);
        var distant = new BlockPos(29000000, 64, 29000000);
        helper.assertFalse(helper.getLevel().hasChunkAt(distant), "Test chunk already loaded");
        row.putLong("Pos", distant.asLong());
        var load = TradeDirectory.class.getDeclaredMethod("load", CompoundTag.class, net.minecraft.core.HolderLookup.Provider.class);
        load.setAccessible(true);
        var restored = (TradeDirectory) load.invoke(null, saved, helper.getLevel().registryAccess());
        entry = restored.search(server, "minecraft:diamond", 0).getFirst();
        helper.assertFalse(entry.loaded(), "Unloaded post marked live");
        helper.assertValueEqual(entry.stock(), 7, "Last known stock lost on reload");
        helper.assertFalse(helper.getLevel().hasChunkAt(distant), "Search loaded distant terrain");
        var buffer = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            var packet = new com.ashley.ceconomy.packet.TradeFindSnapshot(UUID.randomUUID(), false, "", 0, 0, 1, List.of(entry));
            com.ashley.ceconomy.packet.TradeFindSnapshot.STREAM_CODEC.encode(buffer, packet);
            var decoded = com.ashley.ceconomy.packet.TradeFindSnapshot.STREAM_CODEC.decode(buffer).entries().getFirst();
            helper.assertValueEqual(decoded.stock(), 7, "Packet lost stock");
            helper.assertFalse(decoded.loaded(), "Packet lost unloaded status");
        } finally { buffer.release(); }
        row.remove("Stock");
        restored = (TradeDirectory) load.invoke(null, saved, helper.getLevel().registryAccess());
        helper.assertValueEqual(restored.search(server, "", 0).getFirst().stock(), -1, "Old save guessed zero stock");
        helper.succeed();
    }

    @GameTest(templateNamespace = "ceconomy", template = "trade_test_empty")
    public static void finderCachesLargeDirectoryAndUpdatesAdminStock(GameTestHelper helper) throws Exception {
        helper.setBlock(BlockPos.ZERO, BlockRegistry.TRADING_POST.get());
        var post = (TradingPostBlockEntity) helper.getBlockEntity(BlockPos.ZERO);
        post.setTradeStack(new ItemStack(Items.DIAMOND));
        post.setAdminMode(true);
        var server = helper.getLevel().getServer();
        var directory = TradeDirectory.get(server);
        var entry = directory.search(server, "minecraft:diamond", 0).stream()
                .filter(e -> e.pos().equals(post.getBlockPos())).findFirst().orElseThrow();
        helper.assertValueEqual(entry.stock(), TradeDirectory.UNLIMITED_STOCK, "Admin post reports finite stock");
        var saved = new TradeDirectory();
        saved.update(post);
        var tag = saved.save(new CompoundTag(), helper.getLevel().registryAccess());
        var template = tag.getList("Entries", 10).getCompound(0);
        var rows = new ListTag();
        for (int i = 0; i < 420; i++) {
            var row = template.copy();
            row.putLong("Pos", new BlockPos(29000000 + i, 64, 29000000).asLong());
            row.putLong("Price", 420 - i);
            row.putBoolean("Buying", i % 2 == 0);
            rows.add(row);
        }
        tag.put("Entries", rows);
        var load = TradeDirectory.class.getDeclaredMethod("load", CompoundTag.class, net.minecraft.core.HolderLookup.Provider.class);
        load.setAccessible(true);
        var restored = (TradeDirectory) load.invoke(null, tag, helper.getLevel().registryAccess());
        var all = restored.search(server, "", 0);
        helper.assertValueEqual(all.size(), 420, "Large directory lost trades");
        helper.assertValueEqual(all.getFirst().price(), 1L, "Directory not sorted by price");
        helper.assertTrue(all.getFirst() == restored.search(server, "", 0).getFirst(), "Page request rebuilt unchanged catalog");
        helper.assertValueEqual(restored.search(server, "MINECRAFT:DIAMOND", 2).size(), 210, "Cached search/filter incorrect");
        var grouped = restored.searchGroups(server, "minecraft:diamond", 0);
        helper.assertValueEqual(grouped.size(), 1, "Identical items were split into separate listings");
        helper.assertValueEqual(grouped.getFirst().locations().size(), 420, "Grouped listing lost locations");
        helper.assertTrue(grouped.getFirst() == restored.searchGroups(server, "", 0).getFirst(), "Page request rebuilt groups");
        helper.assertValueEqual(restored.searchGroups(server, "", 2).getFirst().locations().size(), 210, "Grouped buying filter incorrect");
        helper.assertValueEqual(restored.searchGroups(server, "missing item", 0).size(), 0, "Grouped search ignored query");
        helper.assertValueEqual(all.getFirst().stock(), TradeDirectory.UNLIMITED_STOCK, "Saved admin stock lost unlimited status");
        helper.assertFalse(helper.getLevel().hasChunkAt(all.getFirst().pos()), "Search loaded distant chunk");
        var buffer = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            var session = UUID.randomUUID();
            var packet = com.ashley.ceconomy.packet.TradeFindSnapshot.forPage(session, false,
                    new com.ashley.ceconomy.packet.TradeFindRequest(session, "", 0, 0, 0, 139), grouped);
            com.ashley.ceconomy.packet.TradeFindSnapshot.STREAM_CODEC.encode(buffer, packet);
            var decoded = com.ashley.ceconomy.packet.TradeFindSnapshot.STREAM_CODEC.decode(buffer);
            helper.assertValueEqual(decoded.entries().size(), 3, "Location response exceeds page bound");
            helper.assertValueEqual(decoded.locationTotals().getFirst(), 420, "Packet lost full location count");
            helper.assertValueEqual(decoded.locationPage(), 139, "Packet lost location page");
            helper.assertTrue(buffer.writerIndex() < 4096, "Large directory generated an oversized page");
            helper.assertValueEqual(decoded.entries().getLast().price(), 420L, "Grouped packet lost location prices/order");
            helper.assertValueEqual(decoded.entries().getFirst().stock(),
                    TradeDirectory.UNLIMITED_STOCK, "Packet lost unlimited stock");
        } finally { buffer.release(); }
        post.setAdminMode(false);
        post.setItem(0, new ItemStack(Items.DIAMOND, 9));
        entry = directory.search(server, "minecraft:diamond", 0).stream()
                .filter(e -> e.pos().equals(post.getBlockPos())).findFirst().orElseThrow();
        helper.assertValueEqual(entry.stock(), 9, "Inventory change did not invalidate cached admin stock");
        post.setHiddenFromFind(true);
        helper.assertFalse(directory.search(server, "minecraft:diamond", 0).stream().anyMatch(e -> e.pos().equals(post.getBlockPos())),
                "Hidden offer remained in cached directory");
        helper.succeed();
    }

    @GameTest(templateNamespace = "ceconomy", template = "trade_test_empty")
    public static void finderGroupsExactComponentsAndRetainsOffers(GameTestHelper helper) {
        var plain = new ItemStack(Items.DIAMOND);
        var firstVariant = plain.copy();
        var secondVariant = plain.copy();
        var firstTag = new CompoundTag(); firstTag.putString("variant", "first");
        var secondTag = new CompoundTag(); secondTag.putString("variant", "second");
        firstVariant.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(firstTag));
        secondVariant.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(secondTag));
        var entries = List.of(
                new TradeDirectory.Entry("minecraft:overworld", BlockPos.ZERO, plain, 1, 10, false, false, 5, true),
                new TradeDirectory.Entry("minecraft:the_nether", BlockPos.ZERO, plain.copyWithCount(2), 4, 30, true, true, TradeDirectory.UNLIMITED_STOCK, false),
                new TradeDirectory.Entry("minecraft:overworld", new BlockPos(1, 0, 0), firstVariant, 1, 10, false),
                new TradeDirectory.Entry("minecraft:overworld", new BlockPos(2, 0, 0), secondVariant, 1, 10, false));
        var groups = TradeGroups.group(entries);
        helper.assertValueEqual(groups.size(), 3, "Different custom data grouped by item ID/display name");
        helper.assertValueEqual(groups.getFirst().locations().size(), 2, "Identical components separated by stack count or offer");
        var other = groups.getFirst().locations().getLast();
        helper.assertValueEqual(other.amount(), 4, "Group lost location quantity");
        helper.assertValueEqual(other.price(), 30L, "Group lost location price");
        helper.assertTrue(other.buying() && other.quoted(), "Group lost offer type");
        helper.assertValueEqual(other.dimension(), "minecraft:the_nether", "Group lost dimension");
        helper.succeed();
    }

    @GameTest(templateNamespace = "ceconomy", template = "trade_test_empty")
    public static void standaloneDefaultsAndVanillaTrading(GameTestHelper helper) {
        if (Boolean.getBoolean("ceconomy.vendorTradeTests")) { helper.succeed(); return; }
        helper.assertFalse(com.ashley.ceconomy.config.CEconomyConfig.COMMON.tradeSheetEnabled.get(), "Remote loading enabled by default");
        helper.assertFalse(com.ashley.ceconomy.config.CEconomyConfig.COMMON.tradeSheetAutoLoad.get(), "Remote startup enabled by default");
        helper.assertTrue(com.ashley.ceconomy.config.CEconomyConfig.COMMON.tradeSheetId.get().isEmpty(), "Bundled spreadsheet ID");
        helper.assertTrue(com.ashley.ceconomy.config.CEconomyConfig.COMMON.tradeSheetTab.get().isEmpty(), "Bundled spreadsheet tab");
        helper.assertTrue(com.ashley.ceconomy.config.CEconomyConfig.COMMON.tradeSheetCsvUrl.get().isEmpty(), "Bundled CSV URL");
        helper.assertTrue(com.ashley.ceconomy.config.CEconomyConfig.COMMON.tradeSheetCredentialsFile.get().isEmpty(), "Bundled credentials path");
        helper.assertFalse(com.ashley.ceconomy.config.CEconomyConfig.COMMON.tradeSheetApi.get(), "API mode enabled by default");
        for (String mod : List.of("etched", "hostilenetworks", "calemicrime", "curios", "ftbteams", "jade"))
            helper.assertFalse(net.neoforged.fml.ModList.get().isLoaded(mod), "Standalone test unexpectedly includes " + mod);
        try {
            LegacyTradeItem.convert("etched:etched_music_disc", TagParser.parseTag("{Music:{Url:\"https://example.com/music.ogg\"}}"), 0);
            helper.fail("Absent legacy adapter silently accepted");
        } catch (Exception expected) {
            helper.assertTrue(expected.getMessage().contains("adapter"), "Missing adapter error is unclear");
        }
        helper.setBlock(BlockPos.ZERO, BlockRegistry.TRADING_POST.get());
        TradingPostBlockEntity post = (TradingPostBlockEntity) helper.getBlockEntity(BlockPos.ZERO);
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        ItemStack wallet = new ItemStack(com.ashley.ceconomy.registry.ItemRegistry.WALLET.get());
        player.setPos(post.getBlockPos().getCenter());
        var balance = ((com.ashley.ceconomy.item.WalletItem) wallet.getItem()).getCurrencyInventory(wallet);
        balance.setCurrency(1000); player.getInventory().setItem(0, wallet);
        TradeRow sell = new TradeRow("vanilla_sell", false, true, "minecraft:diamond", 2, true, 100, 200, 5, 0);
        post.setFileKey("vanilla_sell");
        post.applyDefinition(TradeCatalog.validate(List.of(sell), helper.getLevel().registryAccess()).get("vanilla_sell"));
        com.ashley.ceconomy.api.general.TradeHelper.handleTrade(post, 0, 4, helper.getLevel(), player);
        helper.assertValueEqual(balance.getCurrency(), 795L, "Bulk purchase price not authoritative");
        helper.assertValueEqual(com.ashley.ceconomy.api.helper.InventoryHelper.countItems(player.getInventory(), new ItemStack(Items.DIAMOND)), 4, "Purchased items missing");
        helper.assertValueEqual(post.getTradePrice(), 110L, "Successful purchase did not vary price");
        post.setFileKey("vanilla_buy");
        TradeRow buy = new TradeRow("vanilla_buy", true, true, "minecraft:diamond", 2, true, 50, 20, 5, 0);
        post.applyDefinition(TradeCatalog.validate(List.of(buy), helper.getLevel().registryAccess()).get("vanilla_buy"));
        com.ashley.ceconomy.api.general.TradeHelper.handleTrade(post, 0, 2, helper.getLevel(), player);
        helper.assertValueEqual(balance.getCurrency(), 845L, "Sell payment missing");
        helper.assertValueEqual(com.ashley.ceconomy.api.helper.InventoryHelper.countItems(player.getInventory(), new ItemStack(Items.DIAMOND)), 2, "Sold items not consumed");
        helper.assertValueEqual(post.getTradePrice(), 45L, "Successful sell did not vary price");
        helper.succeed();
    }

    @GameTest(templateNamespace = "ceconomy", template = "trade_test_empty", timeoutTicks = 200)
    public static void installedVendorComponentsRoundTrip(GameTestHelper helper) throws Exception {
        int decoded = 0, albums = 0, models = 0;
        var registries = helper.getLevel().registryAccess();
        for (TradeRow row : rows()) {
            if (!row.stackForSale().contains("{")) continue;
            String id = row.stackForSale().substring(0, row.stackForSale().indexOf('{'));
            // The installed CalemiCrime jar still depends on ceconomynextgen and cannot load
            // alongside the renamed build. Its six Pool payloads are tested via vanilla custom_data.
            if (id.equals("calemicrime:loot_box")) continue;
            helper.assertTrue(BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(id)), "Missing verification mod item " + id);
            ItemStack stack = LegacyTradeItem.parse(row.tradeName(), row.stackForSale(), registries);
            CompoundTag saved = (CompoundTag) stack.save(registries);
            ItemStack modern = LegacyTradeItem.parse(row.tradeName(), saved.toString(), registries);
            helper.assertTrue(ItemStack.matches(stack, modern), "Modern item was changed on reparse: " + row.tradeName());
            CompoundTag expected = LegacyTradeItem.convert(id, TagParser.parseTag(
                    row.stackForSale().substring(row.stackForSale().indexOf('{'))), 0).getCompound("components");
            CompoundTag actual = saved.getCompound("components");
            if (id.equals("etched:album_cover")) {
                albums++;
                assertAlbum(helper, expected.getCompound("etched:album_cover"), actual.getCompound("etched:album_cover"), row.tradeName());
            } else if (id.equals("hostilenetworks:data_model")) {
                models++;
                helper.assertTrue(expected.getString("hostilenetworks:data_model").equals(actual.getString("hostilenetworks:data_model")),
                        "Model ID lost: " + row.tradeName());
                helper.assertValueEqual(actual.getInt("hostilenetworks:data"), expected.getInt("hostilenetworks:data"), "Model progress lost");
            }
            decoded++;
        }
        helper.assertValueEqual(decoded, 90, "Expected all 90 compatible legacy payloads");
        helper.assertValueEqual(albums, 31, "Missing music albums");
        helper.assertValueEqual(models, 28, "Missing HNN models");
        CEconomyMain.LOGGER.info("Trade verification: {} real vendor stacks decoded; {} Etched albums, {} HNN models", decoded, albums, models);
        helper.succeed();
    }

    private static void assertAlbum(GameTestHelper helper, CompoundTag expected, CompoundTag actual, String name) {
        ListTag items = expected.getList("items", 10), saved = actual.getList("items", 10);
        for (int i = 0; i < items.size(); i++) assertRecord(helper, items.getCompound(i), saved.getCompound(i), name);
        assertRecord(helper, expected.getCompound("coverStack"), actual.getCompound("coverStack"), name);
    }

    private static void assertRecord(GameTestHelper helper, CompoundTag expected, CompoundTag actual, String name) {
        var registryOps = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        ItemStack restored = ItemStack.CODEC.parse(registryOps, actual).getOrThrow();
        CompoundTag e = expected.getCompound("components");
        // ItemStack's saved patch omits values equal to the item's defaults. Compare
        // the effective components so default disc colours are verified too.
        CompoundTag a = (CompoundTag) net.minecraft.core.component.DataComponentMap.CODEC
                .encodeStart(registryOps, restored.getComponents()).getOrThrow();
        helper.assertTrue(e.getList("etched:music", 10).equals(a.getList("etched:music", 10)), "Music URL/artist/title changed: " + name);
        CompoundTag ed = e.getCompound("etched:disc_appearance"), ad = a.getCompound("etched:disc_appearance");
        for (String key : List.of("discColor", "labelPrimaryColor", "labelSecondaryColor"))
            helper.assertValueEqual(ad.getInt(key) & 0xFFFFFF, ed.getInt(key) & 0xFFFFFF, "Disc colour changed: " + name);
        helper.assertTrue(ed.getString("pattern").equals(ad.getString("pattern")), "Disc pattern changed");
        if (e.contains("minecraft:custom_name"))
            helper.assertTrue(text(e.getString("minecraft:custom_name")).equals(text(a.getString("minecraft:custom_name"))), "Record name changed: " + name);
    }

    private static net.minecraft.network.chat.Component text(String json) {
        return net.minecraft.network.chat.ComponentSerialization.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE,
                TradeDocument.strictJson(json)).getOrThrow();
    }

    @GameTest(templateNamespace = "ceconomy", template = "trade_test_empty")
    public static void nativeFileKeyAndUnloadedPostApplyLatestDefinitions(GameTestHelper helper) {
        var registry = helper.getLevel().registryAccess();
        TradeRow row = new TradeRow("native_link", false, true, "minecraft:stone", 2, true, 100, 110, .25, .5);
        TradeManager manager = TradeManager.get(helper.getLevel().getServer());
        manager.catalog().commit(TradeCatalog.validate(List.of(row), registry));
        TradingPostBlockEntity first = new TradingPostBlockEntity(BlockPos.ZERO, BlockRegistry.TRADING_POST.get().defaultBlockState());
        first.setFileKey("native_link"); first.applyDefinition(manager.catalog().definitions().get("native_link"));
        first.getInventory().setStackInSlot(8, new ItemStack(Items.DIAMOND, 11));
        first.onSuccessfulTrade(6);
        CompoundTag tag = first.saveWithoutMetadata(registry);
        helper.assertTrue(tag.getString("FileKey").equals("native_link"), "FileKey absent from native save");
        TradeRow latest = new TradeRow("native_link", false, true, "minecraft:gold_ingot", 3, true, 100, 115, .25, .5);
        manager.catalog().commit(TradeCatalog.validate(List.of(latest), registry));
        TradingPostBlockEntity unloaded = new TradingPostBlockEntity(BlockPos.ZERO, BlockRegistry.TRADING_POST.get().defaultBlockState());
        unloaded.loadWithComponents(tag, registry); unloaded.setLevel(helper.getLevel()); unloaded.onLoad();
        helper.assertTrue(unloaded.getTradeStack().is(Items.GOLD_INGOT), "Unloaded post did not receive newest definition");
        helper.assertValueEqual(unloaded.getTradeAmount(), 3, "New amount not applied");
        helper.assertTrue(unloaded.getPriceState().current() == 100.75, "Fractional price reset by ordinary load");
        helper.assertValueEqual(unloaded.getInventory().getStackInSlot(8).getCount(), 11, "Stock changed");
        TradeRow remaining = new TradeRow("another", false, true, "minecraft:stone", 1, false, 5, 5, 0, 0);
        manager.catalog().commit(TradeCatalog.validate(List.of(remaining), registry)); manager.attach(unloaded);
        helper.assertFalse(unloaded.isTradeValid(), "Removed key still active");
        helper.assertFalse(unloaded.isRemoved(), "Removed key deleted its block entity");
        helper.assertValueEqual(unloaded.getInventory().getStackInSlot(8).getCount(), 11, "Removed key wiped stock");
        unloaded.setRemoved();
        helper.succeed();
    }

    @GameTest(templateNamespace = "ceconomy", template = "trade_test_empty")
    public static void malformedModernEtchedTrackNeverBecomesDefault(GameTestHelper helper) {
        try {
            LegacyTradeItem.parse("bad_modern_music",
                    "etched:etched_music_disc[etched:music=[{Url:\"https://example.com/valid.mp3\"},{Url:\"not a URL\"}]]",
                    helper.getLevel().registryAccess());
            helper.fail("Invalid track was silently stripped/defaulted");
        } catch (IllegalArgumentException expected) {
            helper.assertTrue(expected.getMessage().contains("bad_modern_music"), "Error did not identify tradeName");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = "ceconomy", template = "trade_test_empty")
    public static void modelIterationsAndCustomLootDataSurviveRealCodecs(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        ItemStack model = LegacyTradeItem.parse("model_progress",
                "hostilenetworks:data_model{data_model:{id:\"hostilenetworks:zombie\",data:321,iterations:123}}", registries);
        CompoundTag c = ((CompoundTag) model.save(registries)).getCompound("components");
        helper.assertValueEqual(c.getInt("hostilenetworks:data"), 321, "Model data changed");
        helper.assertValueEqual(c.getInt("hostilenetworks:iterations"), 123, "Model iterations changed");
        CompoundTag pool = new CompoundTag(); pool.putString("Pool", "cosmetic");
        CompoundTag loot = LegacyTradeItem.convert("calemicrime:loot_box", pool, 0);
        // This installed Crime version reads DataComponents.CUSTOM_DATA. Decode on a vanilla
        // stand-in because its old CEconomy dependency prevents loading its registered item.
        loot.putString("id", "minecraft:stone");
        ItemStack parsed = LegacyTradeItem.parse("loot_data", loot.toString(), registries);
        helper.assertTrue(((CompoundTag) parsed.save(registries)).getCompound("components")
                .getCompound("minecraft:custom_data").getString("Pool").equals("cosmetic"), "Loot pool stripped");
        helper.succeed();
    }

    @GameTest(templateNamespace = "ceconomy", template = "trade_test_empty")
    public static void reloadCommandRequiresOperatorPermission(GameTestHelper helper) {
        var dispatcher = helper.getLevel().getServer().getCommands().getDispatcher();
        var source = helper.getLevel().getServer().createCommandSourceStack();
        var denied = dispatcher.parse("ceconomy trades reload", source.withPermission(1));
        var allowed = dispatcher.parse("ceconomy trades reload", source.withPermission(2));
        helper.assertTrue(denied.getReader().canRead(), "Non-operator can invoke trade reload");
        helper.assertFalse(allowed.getReader().canRead(), "Operator cannot invoke trade reload");
        helper.succeed();
    }

    @GameTest(templateNamespace = "ceconomy", template = "trade_test_empty", timeoutTicks = 200)
    public static void actualManagerReloadAndValidationFailureKeepLastValidCache(GameTestHelper helper) throws Exception {
        var config = com.ashley.ceconomy.config.CEconomyConfig.COMMON;
        boolean previousMode = config.tradeSheetEnabled.get();
        Path local = net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get().resolve("calemieconomy/Trades.json");
        Path cache = net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get().resolve("ceconomy/Trades.last-valid.json");
        byte[] previous = Files.exists(local) ? Files.readAllBytes(local) : null;
        Files.createDirectories(local.getParent());
        TradeRow valid = new TradeRow("manager_test", false, true, "minecraft:stone", 2, false, 50, 50, 0, 0);
        Files.writeString(local, TradeDocument.normalized(List.of(valid)));
        config.tradeSheetEnabled.set(false);
        TradeManager manager = TradeManager.get(helper.getLevel().getServer());
        java.util.concurrent.atomic.AtomicReference<String> outcome = new java.util.concurrent.atomic.AtomicReference<>();
        manager.reload(message -> {
            if (!message.startsWith("Reloaded ")) return;
            try {
                helper.assertTrue(helper.getLevel().getServer().isSameThread(), "Reload published off the server thread");
                String lastValid = Files.readString(cache);
                Files.writeString(local, TradeDocument.normalized(List.of(new TradeRow(
                        "broken_manager_trade", false, true, "not_installed:missing_item", 1, false, 1, 1, 0, 0))));
                manager.reload(failure -> {
                    if (!failure.startsWith("Trade reload failed")) return;
                    try {
                        helper.assertTrue(failure.contains("broken_manager_trade"), "Validation error lost tradeName");
                        helper.assertTrue(manager.catalog().definitions().containsKey("manager_test"), "Failure replaced active definitions");
                        helper.assertTrue(lastValid.equals(Files.readString(cache)), "Failure replaced last-valid cache");
                        if (previous == null) Files.deleteIfExists(local); else Files.write(local, previous);
                        config.tradeSheetEnabled.set(previousMode);
                        outcome.set("passed");
                    } catch (Exception error) { outcome.set(error.toString()); }
                });
            } catch (Exception error) { outcome.set(error.toString()); }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(outcome.get() != null, "Waiting for async manager reload");
            helper.assertTrue("passed".equals(outcome.get()), "Manager reload failed: " + outcome.get());
        });
    }
}
