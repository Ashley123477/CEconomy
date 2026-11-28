package com.ashley.ceconomy.gametest;

import com.ashley.ceconomy.api.trade.*;
import com.ashley.ceconomy.api.helper.InventoryHelper;
import com.ashley.ceconomy.block.entity.*;
import com.ashley.ceconomy.registry.*;
import com.ashley.ceconomy.screen.handler.BulkTradeScreenHandler;
import com.ashley.ceconomy.packet.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.server.network.*;
import net.minecraft.world.item.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import java.util.*;
import java.lang.reflect.Proxy;
import java.util.concurrent.CompletableFuture;

@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid="ceconomy", bus=EventBusSubscriber.Bus.MOD)
public final class MatchingTradeGameTests {
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void matchingPacketsRequireAuthorizedNearbyCurrentMenu(GameTestHelper h) {
        var f=fixture(h,false);
        try {
            new MatchingQuotePacket(f.post.getBlockPos(),1,4,false,new UUID(0,0)).handle(context(f.player));
            h.assertTrue(f.sent.isEmpty(),"Quote issued without menu");
            var menu=new BulkTradeScreenHandler(1,f.player.getInventory(),f.post,false); f.player.containerMenu=menu;
            f.player.setPos(f.post.getBlockPos().getCenter().add(20,0,0));
            new MatchingQuotePacket(f.post.getBlockPos(),1,4,false,new UUID(0,0)).handle(context(f.player));
            h.assertTrue(f.sent.isEmpty(),"Distant player received quote");
            f.player.setPos(f.post.getBlockPos().getCenter()); f.post.setSecurityOwner(UUID.randomUUID(),"other");
            new MatchingQuotePacket(f.post.getBlockPos(),1,4,false,new UUID(0,0)).handle(context(f.player));
            h.assertTrue(f.sent.isEmpty(),"Unauthorized player received quote");
            f.post.setSecurityOwner(f.player.getUUID(),"owner");
            new MatchingQuotePacket(f.post.getBlockPos(),1,4,false,new UUID(0,0)).handle(context(f.player));
            var payload=f.sent.stream().filter(p -> p instanceof ClientboundCustomPayloadPacket c
                && c.payload() instanceof MatchingQuoteSyncPacket).map(p -> (MatchingQuoteSyncPacket)((ClientboundCustomPayloadPacket)p).payload()).findFirst().orElseThrow();
            f.player.containerMenu=f.player.inventoryMenu;
            new MatchingQuotePacket(f.post.getBlockPos(),1,0,true,payload.display().id()).handle(context(f.player));
            f.player.containerMenu=new BulkTradeScreenHandler(2,f.player.getInventory(),f.post,false);
            new MatchingQuotePacket(f.post.getBlockPos(),1,0,true,payload.display().id()).handle(context(f.player));
            h.assertValueEqual(f.bank.getCurrencyInventory().getCurrency(),1000L,"Closed/wrong menu spent funds");
            h.assertTrue(ItemStack.matches(f.player.getInventory().getItem(9),variant("Alpha",2)),"Closed menu consumed items");
            var dispatcher=h.getLevel().getServer().getCommands().getDispatcher();
            var source=h.getLevel().getServer().createCommandSourceStack();
            var pos=f.post.getBlockPos(); String command="ceconomy matching clear "+pos.getX()+" "+pos.getY()+" "+pos.getZ();
            h.assertTrue(dispatcher.parse(command,source.withPermission(1)).getReader().canRead(),"Non-operator can configure binding");
            h.assertFalse(dispatcher.parse(command,source.withPermission(2)).getReader().canRead(),"Operator binding command absent");
        } finally { TradeMatchRegistry.unregister(f.id); }
        h.succeed();
    }
    @SubscribeEvent public static void register(RegisterGameTestsEvent event) {
        if (!Boolean.getBoolean("ceconomy.tradeTests")) return;
        for (var method : MatchingTradeGameTests.class.getDeclaredMethods())
            if (method.isAnnotationPresent(GameTest.class)) event.register(method);
    }
    private record Fixture(ServerPlayer player, TradingPostBlockEntity post, BankBlockEntity bank,
                           ResourceLocation id, List<Packet<?>> sent) {}
    private static Fixture fixture(GameTestHelper h, boolean admin) {
        var profile = new GameProfile(UUID.randomUUID(), "matching-test");
        var player = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), profile, ClientInformation.createDefault());
        List<Packet<?>> sent = new ArrayList<>();
        player.connection = new ServerGamePacketListenerImpl(h.getLevel().getServer(), new Connection(PacketFlow.SERVERBOUND),
                player, CommonListenerCookie.createInitial(profile, false)) {
            @Override public void send(Packet<?> packet) { sent.add(packet); }
            @Override public boolean hasChannel(ResourceLocation id) { return false; }
        };
        h.setBlock(new BlockPos(1,1,1), BlockRegistry.TRADING_POST.get());
        h.setBlock(new BlockPos(2,1,1), BlockRegistry.BANK.get());
        TradingPostBlockEntity post = h.getBlockEntity(new BlockPos(1,1,1));
        BankBlockEntity bank = h.getBlockEntity(new BlockPos(2,1,1));
        post.setSecurityOwner(player.getUUID(), "owner"); bank.setSecurityOwner(player.getUUID(), "owner");
        post.setTradeStack(new ItemStack(Items.PAPER)); post.setTradeAmount(1); post.setTradePrice(1);
        post.setBuyMode(true); post.setAdminMode(admin); bank.getCurrencyInventory().setCurrency(1000);
        player.setPos(post.getBlockPos().getCenter());
        var wallet = new ItemStack(ItemRegistry.WALLET.get()); player.getInventory().setItem(0, wallet);
        var id = ResourceLocation.fromNamespaceAndPath("ceconomy", "matching_test_" + UUID.randomUUID());
        TradeMatchRegistry.register(id, new NamedItemPriceProvider(Map.of("Alpha", 20L, "Beta", 10L)));
        post.setMatchBinding(new TradeMatchBinding(id, TradeMatchBinding.PartialPolicy.ALL_OR_NOTHING, new CompoundTag()));
        player.getInventory().setItem(9, variant("Alpha", 2)); player.getInventory().setItem(10, variant("Beta", 3));
        return new Fixture(player, post, bank, id, sent);
    }
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void inventorySalePacketsExplainMissingWallet(GameTestHelper h) {
        var f = fixture(h, false);
        try {
            var wallet = f.player.getInventory().getItem(0);
            f.player.getInventory().setItem(0, ItemStack.EMPTY);
            for (int mode : new int[]{InventorySellService.ONE, InventorySellService.STACK, InventorySellService.ALL}) {
                var menu = new BulkTradeScreenHandler(mode + 1, f.player.getInventory(), f.post, false);
                f.player.containerMenu = menu;
                var catalog = InventorySellService.catalog(f.post, f.player, null);
                menu.setInventoryCatalog(catalog);
                f.sent.clear();
                new InventorySellPacket(f.post.getBlockPos(), menu.containerId, 1, 9, mode,
                        catalog.display().token()).handle(context(f.player));
                var response = lastPayload(f, InventorySellSyncPacket.class);
                h.assertValueEqual(response.status(), "error.ceconomy.trading_post.no_wallet", "Sale hid missing-wallet reason");
                h.assertValueEqual(response.actionId(), 1, "Missing-wallet response lost action acknowledgement");
                h.assertTrue(response.soldSlots().isEmpty(), "Missing-wallet sale reported success");
                h.assertTrue(ItemStack.matches(f.player.getInventory().getItem(9), variant("Alpha", 2)), "Missing-wallet sale consumed items");
                h.assertTrue(ItemStack.matches(f.player.getInventory().getItem(10), variant("Beta", 3)), "Missing-wallet sale consumed other items");
                h.assertValueEqual(f.bank.getCurrencyInventory().getCurrency(), 1000L, "Missing-wallet sale debited bank");
            }
            f.player.getInventory().setItem(0, wallet);
            var menu = new BulkTradeScreenHandler(4, f.player.getInventory(), f.post, false);
            f.player.containerMenu = menu;
            var catalog = InventorySellService.catalog(f.post, f.player, null);
            menu.setInventoryCatalog(catalog);
            new InventorySellPacket(f.post.getBlockPos(), 4, 2, 9, InventorySellService.ONE,
                    catalog.display().token()).handle(context(f.player));
            h.assertValueEqual(lastPayload(f, InventorySellSyncPacket.class).status(), "", "Restored wallet did not allow sale");
            h.assertValueEqual(walletBalance(f), 20L, "Restored wallet did not receive payment");
        } finally { TradeMatchRegistry.unregister(f.id); }
        h.succeed();
    }

    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void matchingQuotePacketsExplainMissingWallet(GameTestHelper h) {
        var f = fixture(h, false);
        try {
            var menu = new BulkTradeScreenHandler(1, f.player.getInventory(), f.post, false);
            f.player.containerMenu = menu;
            var wallet = f.player.getInventory().getItem(0);
            f.player.getInventory().setItem(0, ItemStack.EMPTY);
            new MatchingQuotePacket(f.post.getBlockPos(), 1, 4, false, new UUID(0, 0)).handle(context(f.player));
            var response = lastPayload(f, MatchingQuoteSyncPacket.class);
            h.assertValueEqual(response.status(), "error.ceconomy.trading_post.no_wallet", "Quote hid missing-wallet reason");
            h.assertTrue(response.display() == null, "Missing wallet produced a quote");
            f.player.getInventory().setItem(0, wallet);
            new MatchingQuotePacket(f.post.getBlockPos(), 1, 4, false, new UUID(0, 0)).handle(context(f.player));
            var quoteId = lastPayload(f, MatchingQuoteSyncPacket.class).display().id();
            f.player.getInventory().setItem(0, ItemStack.EMPTY);
            new MatchingQuotePacket(f.post.getBlockPos(), 1, 0, true, quoteId).handle(context(f.player));
            h.assertValueEqual(lastPayload(f, MatchingQuoteSyncPacket.class).status(), "error.ceconomy.trading_post.no_wallet",
                    "Confirmation hid missing-wallet reason");
            f.player.getInventory().setItem(0, wallet);
            new MatchingQuotePacket(f.post.getBlockPos(), 1, 0, true, quoteId).handle(context(f.player));
            h.assertValueEqual(lastPayload(f, MatchingQuoteSyncPacket.class).status(), "text.ceconomy.quote_stale",
                    "Missing-wallet rejection retained old quote");
            h.assertValueEqual(f.bank.getCurrencyInventory().getCurrency(), 1000L, "Missing-wallet quote spent funds");
            h.assertTrue(ItemStack.matches(f.player.getInventory().getItem(9), variant("Alpha", 2)), "Missing-wallet quote consumed items");
        } finally { TradeMatchRegistry.unregister(f.id); }
        h.succeed();
    }

    private static <T> T lastPayload(Fixture f, Class<T> type) {
        return f.sent.stream().filter(packet -> packet instanceof ClientboundCustomPayloadPacket)
                .map(packet -> ((ClientboundCustomPayloadPacket) packet).payload())
                .filter(type::isInstance).map(type::cast).reduce((first, last) -> last).orElseThrow();
    }

    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void inventoryClicksSellOneStackAndAllWithoutReplay(GameTestHelper h) {
        var f = fixture(h, false);
        try {
            var catalog = InventorySellService.catalog(f.post, f.player, null);
            h.assertValueEqual(catalog.display().total(), 70L, "Combined variant value incorrect");
            InventorySellService.sell(catalog, catalog.display().token(), f.post, f.player, 9, InventorySellService.ONE);
            h.assertTrue(ItemStack.matches(f.player.getInventory().getItem(9), variant("Alpha", 1)), "Click-one consumed wrong quantity");
            var used = catalog;
            reject(h, () -> InventorySellService.sell(used, used.display().token(), f.post, f.player, 9, InventorySellService.ONE));
            catalog = InventorySellService.catalog(f.post, f.player, catalog);
            InventorySellService.sell(catalog, catalog.display().token(), f.post, f.player, 10, InventorySellService.STACK);
            h.assertTrue(f.player.getInventory().getItem(10).isEmpty(), "Stack gesture left items behind");
            f.player.getInventory().setItem(11, variant("Beta", 2));
            catalog = InventorySellService.catalog(f.post, f.player, catalog);
            var slots = InventorySellService.sell(catalog, catalog.display().token(), f.post, f.player, 9, InventorySellService.ALL);
            h.assertTrue(slots.equals(List.of(9, 11)), "Sell-all selected wrong slots");
            h.assertValueEqual(walletBalance(f), 90L, "Wallet payment incorrect");
            h.assertValueEqual(f.bank.getCurrencyInventory().getCurrency(), 910L, "Bank debit incorrect");
            h.assertValueEqual(InventoryHelper.countItems(f.post, variant("Alpha", 1)), 2, "Alpha components lost");
            h.assertValueEqual(InventoryHelper.countItems(f.post, variant("Beta", 1)), 5, "Beta components lost");
        } finally { TradeMatchRegistry.unregister(f.id); }
        h.succeed();
    }
    private static long walletBalance(Fixture f) {
        return ((com.ashley.ceconomy.item.WalletItem) ItemRegistry.WALLET.get())
                .getCurrencyInventory(f.player.getInventory().getItem(0)).getCurrency();
    }
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty", timeoutTicks=40)
    public static void finderRechecksCreativeVisibilityOnEveryResponse(GameTestHelper h) throws Exception {
        var f = fixture(h, true);
        var stack = new ItemStack(Items.PAPER);
        // Keep this test's unique item on the first page of the shared test directory.
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("! Creative hidden post"));
        f.post.setTradeStack(stack);
        f.post.setHiddenFromFind(true);
        f.player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        var dispatcher = h.getLevel().getServer().getCommands().getDispatcher();
        dispatcher.execute("trades", f.player.createCommandSourceStack());
        var opened = finderSnapshot(f);
        h.assertTrue(opened.entries().stream().anyMatch(e -> e.pos().equals(f.post.getBlockPos())),
                "Creative command did not reveal hidden post");
        f.player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        f.sent.clear();
        new TradeFindRequest(opened.session(), "minecraft:paper", 0, 0).handle(context(f.player));
        h.runAfterDelay(4, () -> {
            try {
                h.assertFalse(finderSnapshot(f).entries().stream().anyMatch(e -> e.pos().equals(f.post.getBlockPos())),
                        "Leaving Creative retained hidden post visibility");
                h.succeed();
            } finally { TradeMatchRegistry.unregister(f.id); }
        });
    }

    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty", timeoutTicks=40)
    public static void finderCommandsAndPacketsCoalesceAndClosingCancelsNavigation(GameTestHelper h) throws Exception {
        var f = fixture(h, true);
        var dispatcher = h.getLevel().getServer().getCommands().getDispatcher();
        dispatcher.execute("trades", f.player.createCommandSourceStack());
        var opened = finderSnapshot(f);
        f.sent.clear();
        for (int i = 0; i < 1000; i++)
            new TradeFindRequest(opened.session(), "item" + i, i % 3, i).handle(context(f.player));
        h.assertTrue(f.sent.isEmpty(), "Navigation bypassed response limit");
        h.runAfterDelay(4, () -> {
            try {
                var latest = finderSnapshot(f);
                h.assertValueEqual(latest.query(), "item999", "Tick handler did not deliver newest navigation");
                h.assertValueEqual(latest.mode(), 0, "Tick handler lost newest filter");
                h.assertValueEqual(f.sent.size(), 1, "Queued navigation emitted extra responses");
                f.sent.clear();
                for (int i = 0; i < 10; i++) {
                    try { dispatcher.execute("trades", f.player.createCommandSourceStack()); }
                    catch (com.mojang.brigadier.exceptions.CommandSyntaxException error) { throw new RuntimeException(error); }
                }
                h.assertTrue(f.sent.isEmpty(), "Repeated commands bypassed response limit");
                new TradeFindRequest(opened.session(), "", -1, 0).handle(context(f.player));
                h.runAfterDelay(4, () -> {
                    try {
                        var reopened = finderSnapshot(f);
                        h.assertTrue(reopened.open() && !reopened.session().equals(opened.session()), "Reopen reused old session");
                        h.assertValueEqual(f.sent.size(), 1, "Reopen flood was not coalesced");
                        f.sent.clear();
                        new TradeFindRequest(reopened.session(), "cancelled", 1, 0).handle(context(f.player));
                        new TradeFindRequest(reopened.session(), "", -1, 0).handle(context(f.player));
                        h.runAfterDelay(4, () -> {
                            try {
                                h.assertTrue(f.sent.isEmpty(), "Closed finder delivered queued navigation");
                                h.succeed();
                            } finally { TradeMatchRegistry.unregister(f.id); }
                        });
                    } catch (RuntimeException | Error error) { TradeMatchRegistry.unregister(f.id); throw error; }
                });
            } catch (RuntimeException | Error error) { TradeMatchRegistry.unregister(f.id); throw error; }
        });
    }
    private static TradeFindSnapshot finderSnapshot(Fixture f) {
        return f.sent.stream().filter(packet -> packet instanceof ClientboundCustomPayloadPacket custom
                && custom.payload() instanceof TradeFindSnapshot).map(packet ->
                (TradeFindSnapshot) ((ClientboundCustomPayloadPacket) packet).payload()).findFirst().orElseThrow();
    }
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void inventoryValuationPacketPreservesDynamicAndUnavailableTotals(GameTestHelper h) {
        for (long total : new long[]{4384, -1}) {
            var display = new InventorySellService.Display(UUID.randomUUID(), List.of(
                    new InventorySellService.Row(9, new ItemStack(Items.PAPER, 64), 100, 4384, "Paper")), 100, total);
            var packet = new InventorySellSyncPacket(BlockPos.ZERO, 3, 1, display, List.of(), "");
            var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), h.getLevel().registryAccess());
            try {
                InventorySellSyncPacket.STREAM_CODEC.encode(buf, packet);
                var decoded = InventorySellSyncPacket.STREAM_CODEC.decode(buf).display();
                h.assertValueEqual(decoded.total(), total, "Packet lost authoritative combined total");
                h.assertTrue(decoded.totalAvailable() == (total >= 0), "Packet lost total availability");
                h.assertValueEqual(decoded.quantity(), 64, "Packet lost quantity");
                h.assertValueEqual(decoded.rows().getFirst().total(), 4384L, "Packet lost dynamic stack value");
                h.assertFalse(buf.isReadable(), "Trailing packet data");
            } finally { buf.release(); }
        }
        h.succeed();
    }
    private static void dynamicBuyer(Fixture f, int amount) {
        f.post.setMatchBinding(null);
        f.post.setTradeStack(new ItemStack(Items.PAPER)); f.post.setTradeAmount(amount);
        f.post.getPriceState().reset();
        f.post.getPriceState().configure(new com.ashley.ceconomy.trades.TradeRow("dynamic", true, true,
                "minecraft:paper", amount, true, 100, 1, 1, 0));
        f.player.getInventory().setItem(9, new ItemStack(Items.PAPER, 64));
        f.player.getInventory().setItem(10, ItemStack.EMPTY);
    }
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void dynamicInventoryStackMatchesBulkPricingAndUpdatesPrice(GameTestHelper h) {
        var f = fixture(h, true);
        try {
            dynamicBuyer(f, 1);
            var catalog = InventorySellService.catalog(f.post, f.player, null);
            h.assertValueEqual(catalog.display().rows().getFirst().total(), 4384L, "Stack retained flat unit pricing");
            InventorySellService.sell(catalog, catalog.display().token(), f.post, f.player, 9, InventorySellService.STACK);
            h.assertValueEqual(walletBalance(f), 4384L, "Stack payout differs from bulk pricing");
            h.assertValueEqual(f.post.getTradePrice(), 36L, "Stack did not advance dynamic price");
            h.assertTrue(f.post.isEmpty(), "Admin buyer retained discarded items");
        } finally { TradeMatchRegistry.unregister(f.id); }
        h.succeed();
    }
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void dynamicInventoryAllPricesCombinedQuantityAndOneAdvancesPrice(GameTestHelper h) {
        var f = fixture(h, true);
        try {
            dynamicBuyer(f, 1);
            var catalog = InventorySellService.catalog(f.post, f.player, null);
            InventorySellService.sell(catalog, catalog.display().token(), f.post, f.player, 9, InventorySellService.ONE);
            h.assertValueEqual(walletBalance(f), 100L, "One-item price incorrect");
            h.assertValueEqual(f.post.getTradePrice(), 99L, "One item did not advance price");
            f.player.getInventory().setItem(10, new ItemStack(Items.PAPER, 64));
            catalog = InventorySellService.catalog(f.post, f.player, catalog);
            long expected = f.post.getBulkTradePrice(127);
            h.assertValueEqual(catalog.display().total(), expected, "Sell-all summed independently priced stacks");
            InventorySellService.sell(catalog, catalog.display().token(), f.post, f.player, 9, InventorySellService.ALL);
            h.assertValueEqual(walletBalance(f), 100L + expected, "Sell-all overpaid");
            h.assertTrue(f.player.getInventory().getItem(9).isEmpty() && f.player.getInventory().getItem(10).isEmpty(), "Sell-all left eligible items");
        } finally { TradeMatchRegistry.unregister(f.id); }
        h.succeed();
    }
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void dynamicSetsCannotBypassSetSizeAndFractionalPriceChangesInvalidateCatalog(GameTestHelper h) {
        var f = fixture(h, true);
        try {
            dynamicBuyer(f, 4);
            h.assertTrue(InventorySellService.catalog(f.post, f.player, null).display().rows().isEmpty(), "Partial-set click offered");
            reject(h, () -> TradeQuoteService.quoteItems(f.post, f.player, Map.of(9, 1)));
            var setQuote = TradeQuoteService.quoteItems(f.post, f.player, Map.of(9, 64));
            h.assertValueEqual(setQuote.display().price(), f.post.getBulkTradePrice(16), "Full sets use flat pricing");
            dynamicBuyer(f, 1);
            var catalog = InventorySellService.catalog(f.post, f.player, null);
            f.post.getPriceState().configure(new com.ashley.ceconomy.trades.TradeRow("dynamic", true, true,
                    "minecraft:paper", 1, true, 100, 1, 0.1, 0));
            f.post.getPriceState().traded(1);
            h.assertValueEqual(f.post.getTradePrice(), 100L, "Fixture should retain rounded display price");
            reject(h, () -> InventorySellService.sell(catalog, catalog.display().token(), f.post, f.player, 9, InventorySellService.STACK));
            h.assertValueEqual(walletBalance(f), 0L, "Changed fractional pricing paid out");
        } finally { TradeMatchRegistry.unregister(f.id); }
        h.succeed();
    }
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void inventoryTokensRejectChangedInventoryProviderAndForgedIds(GameTestHelper h) {
        var f = fixture(h, false);
        try {
            var catalog = InventorySellService.catalog(f.post, f.player, null);
            reject(h, () -> InventorySellService.sell(catalog, UUID.randomUUID(), f.post, f.player, 9, InventorySellService.ONE));
            f.player.getInventory().setItem(9, variant("Alpha", 1));
            reject(h, () -> InventorySellService.sell(catalog, catalog.display().token(), f.post, f.player, 9, InventorySellService.ONE));
            var fresh = InventorySellService.catalog(f.post, f.player, catalog);
            TradeMatchRegistry.reload(f.id, () -> new NamedItemPriceProvider(Map.of("Alpha", 21L, "Beta", 10L)));
            reject(h, () -> InventorySellService.sell(fresh, fresh.display().token(), f.post, f.player, 9, InventorySellService.ALL));
            h.assertValueEqual(walletBalance(f), 0L, "Stale or forged token paid out");
            h.assertValueEqual(f.bank.getCurrencyInventory().getCurrency(), 1000L, "Stale token spent bank funds");
        } finally { TradeMatchRegistry.unregister(f.id); }
        h.succeed();
    }
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty", timeoutTicks=140)
    public static void inventoryTokensExpireWithoutConsumingItems(GameTestHelper h) {
        var f = fixture(h, false);
        var catalog = InventorySellService.catalog(f.post, f.player, null);
        h.runAfterDelay(101, () -> {
            try {
                reject(h, () -> InventorySellService.sell(catalog, catalog.display().token(), f.post, f.player, 9, InventorySellService.ALL));
                h.assertValueEqual(walletBalance(f), 0L, "Expired inventory token paid out");
                h.assertTrue(ItemStack.matches(f.player.getInventory().getItem(9), variant("Alpha", 2)), "Expired token consumed items");
                h.succeed();
            } finally { TradeMatchRegistry.unregister(f.id); }
        });
    }
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void overflowingInventoryAllRejectsButIndividualStackRemainsSellable(GameTestHelper h) {
        var f = fixture(h, true);
        try {
            for (int i = 9; i < 26; i++) f.player.getInventory().setItem(i, variant("Alpha", 64));
            TradeMatchRegistry.reload(f.id, () -> new NamedItemPriceProvider(Map.of("Alpha", com.ashley.ceconomy.trades.TradeRow.MAX_PRICE)));
            var catalog = InventorySellService.catalog(f.post, f.player, null);
            h.assertFalse(catalog.display().totalAvailable(), "Overflowing total advertised as available");
            reject(h, () -> InventorySellService.sell(catalog, catalog.display().token(), f.post, f.player, 9, InventorySellService.ALL));
            h.assertValueEqual(walletBalance(f), 0L, "Overflow awarded currency");
            h.assertValueEqual(InventoryHelper.countItems(f.player.getInventory(), variant("Alpha", 1)), 1088, "Overflow consumed items");
            var fresh = InventorySellService.catalog(f.post, f.player, catalog);
            InventorySellService.sell(fresh, fresh.display().token(), f.post, f.player, 9, InventorySellService.ONE);
            h.assertValueEqual(walletBalance(f), com.ashley.ceconomy.trades.TradeRow.MAX_PRICE, "Individual sale blocked by aggregate overflow");
        } finally { TradeMatchRegistry.unregister(f.id); }
        h.succeed();
    }
    private static ItemStack variant(String name, int count) {
        var stack = new ItemStack(Items.PAPER, count);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        var data = new CompoundTag(); data.putString("Variant", name); data.putInt("Quality", name.equals("Alpha") ? 7 : 3);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        return stack;
    }
    private static void reject(GameTestHelper h, Runnable action) {
        try { action.run(); h.fail("Invalid quote accepted"); }
        catch (IllegalArgumentException | ArithmeticException expected) {}
    }
    private static IPayloadContext context(ServerPlayer player) {
        return (IPayloadContext) Proxy.newProxyInstance(IPayloadContext.class.getClassLoader(), new Class<?>[]{IPayloadContext.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("player")) return player;
                    if (method.getName().equals("enqueueWork")) { ((Runnable) args[0]).run(); return CompletableFuture.completedFuture(null); }
                    throw new UnsupportedOperationException(method.getName());
                });
    }
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void mixedVariantsPreserveExactStockAndPayment(GameTestHelper h) {
        var f = fixture(h, false);
        try {
            var quote = TradeQuoteService.quote(f.post, f.player, 4);
            h.assertValueEqual(quote.display().quantity(), 4, "Wrong mixed quantity");
            h.assertValueEqual(quote.display().price(), 60L, "Wrong mixed price");
            h.assertTrue(TradeQuoteService.commit(quote, f.post, f.player), "Mixed commit failed");
            h.assertFalse(TradeQuoteService.commit(quote, f.post, f.player), "Quote replay succeeded");
            h.assertValueEqual(f.bank.getCurrencyInventory().getCurrency(), 940L, "Bank debit mismatch");
            h.assertValueEqual(((com.ashley.ceconomy.item.WalletItem)ItemRegistry.WALLET.get()).getCurrencyInventory(f.player.getInventory().getItem(0)).getCurrency(), 60L, "Wallet credit mismatch");
            h.assertTrue(f.player.getInventory().getItem(9).isEmpty(), "Alpha not consumed");
            h.assertTrue(ItemStack.matches(f.player.getInventory().getItem(10), variant("Beta",1)), "Beta consumption changed components");
            h.assertValueEqual(InventoryHelper.countItems(f.post, variant("Alpha",1)), 2, "Alpha stock/components lost");
            h.assertValueEqual(InventoryHelper.countItems(f.post, variant("Beta",1)), 2, "Beta stock/components lost");
            var saved = f.post.saveWithFullMetadata(h.getLevel().registryAccess());
            var restored = new TradingPostBlockEntity(f.post.getBlockPos(), f.post.getBlockState());
            restored.loadWithComponents(saved, h.getLevel().registryAccess());
            h.assertTrue(restored.getMatchBinding().equals(f.post.getMatchBinding()), "Binding not persisted");
            h.assertValueEqual(InventoryHelper.countItems(restored, variant("Alpha",1)), 2, "Native stock persistence lost components");
        } finally { TradeMatchRegistry.unregister(f.id); }
        h.succeed();
    }
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void partialPolicyAndAdminStockAreExplicit(GameTestHelper h) {
        var f = fixture(h, true);
        try {
            reject(h, () -> TradeQuoteService.quote(f.post, f.player, 6));
            f.post.setMatchBinding(new TradeMatchBinding(f.id, TradeMatchBinding.PartialPolicy.ALLOW_PARTIAL, new CompoundTag()));
            // Offhand is an eligible sale source under existing inventory rules.
            f.player.getInventory().setItem(40, variant("Beta", 2));
            var quote = TradeQuoteService.quote(f.post, f.player, 10);
            h.assertValueEqual(quote.display().quantity(), 7, "Partial plan omitted offhand");
            h.assertValueEqual(quote.display().price(), 90L, "Partial price wrong");
            h.assertTrue(TradeQuoteService.commit(quote, f.post, f.player), "Partial commit failed");
            h.assertTrue(f.post.isEmpty(), "Admin buyer retained stock");
            h.assertValueEqual(f.bank.getCurrencyInventory().getCurrency(), 1000L, "Admin buyer debited bank");
            h.assertValueEqual(((com.ashley.ceconomy.item.WalletItem)ItemRegistry.WALLET.get()).getCurrencyInventory(f.player.getInventory().getItem(0)).getCurrency(), 90L, "Admin payment wrong");
        } finally { TradeMatchRegistry.unregister(f.id); }
        h.succeed();
    }
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void fundsCapacityAndStockFailuresLeaveEverythingIntact(GameTestHelper h) {
        var f = fixture(h, false);
        try {
            f.bank.getCurrencyInventory().setCurrency(1);
            reject(h, () -> TradeQuoteService.quote(f.post, f.player, 4));
            f.bank.getCurrencyInventory().setCurrency(1000);
            var wallet = ((com.ashley.ceconomy.item.WalletItem)ItemRegistry.WALLET.get()).getCurrencyInventory(f.player.getInventory().getItem(0));
            wallet.setCurrency(wallet.getCurrencyCapacity());
            reject(h, () -> TradeQuoteService.quote(f.post, f.player, 4));
            h.assertValueEqual(wallet.getCurrency(), wallet.getCurrencyCapacity(), "Rejected quote changed full wallet");
            wallet.setCurrency(0);
            for (int i=0; i<f.post.getContainerSize(); i++) f.post.setItem(i, new ItemStack(Items.STONE,64));
            reject(h, () -> TradeQuoteService.quote(f.post, f.player, 4));
            h.assertTrue(ItemStack.matches(f.player.getInventory().getItem(9), variant("Alpha",2)), "Failure consumed items");
            h.assertValueEqual(wallet.getCurrency(), 0L, "Failure minted currency");
            h.assertValueEqual(f.bank.getCurrencyInventory().getCurrency(), 1000L, "Failure debited bank");
        } finally { TradeMatchRegistry.unregister(f.id); }
        h.succeed();
    }
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void staleComponentsAndConfigurationReject(GameTestHelper h) {
        var f = fixture(h, false);
        try {
            var quote = TradeQuoteService.quote(f.post, f.player, 4);
            var changed = variant("Alpha",2); var data = new CompoundTag(); data.putInt("Quality",999);
            changed.set(DataComponents.CUSTOM_DATA, CustomData.of(data)); f.player.getInventory().setItem(9,changed);
            h.assertFalse(TradeQuoteService.commit(quote,f.post,f.player), "Changed components committed");
            f.player.getInventory().setItem(9,variant("Alpha",2)); quote = TradeQuoteService.quote(f.post,f.player,4);
            f.post.setTradeAmount(2);
            h.assertFalse(TradeQuoteService.commit(quote,f.post,f.player), "Changed config committed");
            f.post.setTradeAmount(1); quote = TradeQuoteService.quote(f.post,f.player,4);
            TradeMatchRegistry.reload(f.id, () -> new NamedItemPriceProvider(Map.of("Alpha",21L,"Beta",10L)));
            h.assertFalse(TradeQuoteService.commit(quote,f.post,f.player), "Provider reload committed old quote");
            h.assertValueEqual(f.bank.getCurrencyInventory().getCurrency(),1000L,"Stale quote debited bank");
            h.assertTrue(ItemStack.matches(f.player.getInventory().getItem(9),variant("Alpha",2)),"Stale quote consumed items");
        } finally { TradeMatchRegistry.unregister(f.id); }
        h.succeed();
    }
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty", timeoutTicks=140)
    public static void expiredQuoteRejectsWithoutPayment(GameTestHelper h) {
        var f = fixture(h,false);
        var quote = TradeQuoteService.quote(f.post,f.player,4);
        h.runAfterDelay(TradeQuoteService.LIFETIME_TICKS + 1, () -> {
            try {
                h.assertFalse(TradeQuoteService.commit(quote,f.post,f.player), "Expired quote committed");
                h.assertValueEqual(f.bank.getCurrencyInventory().getCurrency(),1000L,"Expired quote spent funds");
                h.assertTrue(ItemStack.matches(f.player.getInventory().getItem(9),variant("Alpha",2)),"Expired quote consumed items");
                h.succeed();
            } finally { TradeMatchRegistry.unregister(f.id); }
        });
    }
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void overflowingMixedOfferRejectsWithoutMutation(GameTestHelper h) {
        var f = fixture(h,false);
        try {
            for (int i=9; i<26; i++) f.player.getInventory().setItem(i,variant("Alpha",64));
            f.post.setTradeAmount(2);
            TradeMatchRegistry.reload(f.id, () -> new NamedItemPriceProvider(Map.of("Alpha", com.ashley.ceconomy.trades.TradeRow.MAX_PRICE)));
            reject(h, () -> TradeQuoteService.quote(f.post,f.player,1000));
            h.assertValueEqual(f.bank.getCurrencyInventory().getCurrency(),1000L,"Overflow spent funds");
            h.assertValueEqual(InventoryHelper.countItems(f.player.getInventory(),variant("Alpha",1)),1088,"Overflow consumed items");
        } finally { TradeMatchRegistry.unregister(f.id); }
        h.succeed();
    }
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void malformedPlansAndUnavailableProvidersFailClosed(GameTestHelper h) {
        var f = fixture(h,false);
        try {
            for (var selections : List.of(
                    List.of(new TradeMatchProvider.Selection(9,1,0)),
                    List.of(new TradeMatchProvider.Selection(9,3,10)),
                    List.of(new TradeMatchProvider.Selection(0,1,10)),
                    List.of(new TradeMatchProvider.Selection(41,1,10)),
                    List.of(new TradeMatchProvider.Selection(9,1,10),new TradeMatchProvider.Selection(9,1,10)),
                    List.of(new TradeMatchProvider.Selection(9,1,com.ashley.ceconomy.trades.TradeRow.MAX_PRICE+1)))) {
                TradeMatchRegistry.reload(f.id, () -> (ctx,candidates,requested) -> new TradeMatchProvider.Offer(selections,"Invalid"));
                reject(h, () -> TradeQuoteService.quote(f.post,f.player,1));
            }
            TradeMatchRegistry.unregister(f.id);
            reject(h, () -> TradeQuoteService.quote(f.post,f.player,1));
            TradeMatchRegistry.register(f.id,new NamedItemPriceProvider(Map.of("Alpha",20L)));
            try { TradeMatchRegistry.register(f.id,new NamedItemPriceProvider(Map.of("Alpha",30L))); h.fail("Duplicate registered"); }
            catch (IllegalStateException expected) {}
            reject(h, () -> TradeQuoteService.quote(f.post,f.player,1));
            h.assertValueEqual(f.bank.getCurrencyInventory().getCurrency(),1000L,"Invalid plan spent funds");
            h.assertTrue(ItemStack.matches(f.player.getInventory().getItem(9),variant("Alpha",2)),"Invalid plan consumed items");
        } finally { TradeMatchRegistry.unregister(f.id); }
        h.succeed();
    }
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void quotePacketsExposeOfferAndOnlyCommitServerIds(GameTestHelper h) {
        var f = fixture(h,false);
        try {
            var menu = new BulkTradeScreenHandler(1,f.player.getInventory(),f.post,false); f.player.containerMenu=menu;
            new MatchingQuotePacket(f.post.getBlockPos(),1,4,false,new UUID(0,0)).handle(context(f.player));
            var payload = f.sent.stream().filter(p -> p instanceof ClientboundCustomPayloadPacket c
                    && c.payload() instanceof MatchingQuoteSyncPacket).map(p -> (MatchingQuoteSyncPacket)((ClientboundCustomPayloadPacket)p).payload()).findFirst().orElseThrow();
            h.assertValueEqual(payload.display().price(),60L,"Client saw inaccurate price");
            h.assertValueEqual(payload.display().quantity(),4,"Client saw inaccurate quantity");
            new MatchingQuotePacket(f.post.getBlockPos(),1,0,true,UUID.randomUUID()).handle(context(f.player));
            h.assertValueEqual(f.bank.getCurrencyInventory().getCurrency(),1000L,"Forged ID debited bank");
            new MatchingQuotePacket(f.post.getBlockPos(),1,0,true,payload.display().id()).handle(context(f.player));
            h.assertValueEqual(f.bank.getCurrencyInventory().getCurrency(),940L,"Valid quoted packet failed");
            new MatchingQuotePacket(f.post.getBlockPos(),1,0,true,payload.display().id()).handle(context(f.player));
            h.assertValueEqual(f.bank.getCurrencyInventory().getCurrency(),940L,"Packet replay debited twice");
        } finally { TradeMatchRegistry.unregister(f.id); }
        h.succeed();
    }
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void staleFundingStockWalletAndPermissionsCannotCommit(GameTestHelper h) {
        var f=fixture(h,false);
        try {
            var quote=TradeQuoteService.quote(f.post,f.player,4);
            f.bank.getCurrencyInventory().setCurrency(999);
            h.assertFalse(TradeQuoteService.commit(quote,f.post,f.player),"Changed bank committed");
            f.bank.getCurrencyInventory().setCurrency(1000);
            quote=TradeQuoteService.quote(f.post,f.player,4); f.post.setItem(26,new ItemStack(Items.STONE));
            h.assertFalse(TradeQuoteService.commit(quote,f.post,f.player),"Changed stock committed");
            f.post.setItem(26,ItemStack.EMPTY);
            quote=TradeQuoteService.quote(f.post,f.player,4);
            var wallet=((com.ashley.ceconomy.item.WalletItem)ItemRegistry.WALLET.get()).getCurrencyInventory(f.player.getInventory().getItem(0));
            wallet.setCurrency(1);
            h.assertFalse(TradeQuoteService.commit(quote,f.post,f.player),"Changed wallet committed");
            wallet.setCurrency(0);
            quote=TradeQuoteService.quote(f.post,f.player,4); f.post.setSecurityOwner(UUID.randomUUID(),"new owner");
            h.assertFalse(TradeQuoteService.commit(quote,f.post,f.player),"Revoked permissions committed");
            h.assertValueEqual(f.bank.getCurrencyInventory().getCurrency(),1000L,"Rejected quote spent funds");
            h.assertValueEqual(wallet.getCurrency(),0L,"Rejected quote minted payment");
            h.assertTrue(ItemStack.matches(f.player.getInventory().getItem(9),variant("Alpha",2)),"Rejected quote consumed items");
        } finally { TradeMatchRegistry.unregister(f.id); }
        h.succeed();
    }
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void providerFailureAndChangedOfferCannotSpendFunds(GameTestHelper h) {
        var f=fixture(h,false);
        try {
            var rate=new java.util.concurrent.atomic.AtomicLong(20);
            TradeMatchRegistry.reload(f.id, () -> (ctx,candidates,requested) -> new TradeMatchProvider.Offer(
                    List.of(new TradeMatchProvider.Selection(9,1,rate.get())),"Single variant"));
            var quote=TradeQuoteService.quote(f.post,f.player,1); rate.set(21);
            h.assertFalse(TradeQuoteService.commit(quote,f.post,f.player),"Changed provider output committed");
            rate.set(20); quote=TradeQuoteService.quote(f.post,f.player,1);
            TradeMatchRegistry.reload(f.id, () -> (ctx,candidates,requested) -> { throw new IllegalStateException("Unavailable"); });
            h.assertFalse(TradeQuoteService.commit(quote,f.post,f.player),"Failed provider committed");
            boolean rejected=false;
            try { TradeQuoteService.quote(f.post,f.player,1); } catch (IllegalStateException expected) { rejected=true; }
            h.assertTrue(rejected,"Throwing provider created offer");
            h.assertValueEqual(f.bank.getCurrencyInventory().getCurrency(),1000L,"Provider failure spent funds");
            h.assertTrue(ItemStack.matches(f.player.getInventory().getItem(9),variant("Alpha",2)),"Provider failure consumed items");
        } finally { TradeMatchRegistry.unregister(f.id); }
        h.succeed();
    }
}
