package com.ashley.ceconomy.gametest;

import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.api.currency.inventory.*;
import com.ashley.ceconomy.api.item.*;
import com.ashley.ceconomy.api.security.*;
import com.ashley.ceconomy.block.CurrencyNetworkGateBlock;
import com.ashley.ceconomy.block.entity.*;
import com.ashley.ceconomy.config.CEconomyConfig;
import com.ashley.ceconomy.packet.*;
import com.ashley.ceconomy.registry.*;
import com.ashley.ceconomy.screen.handler.*;
import com.ashley.ceconomy.screen.handler.slot.ValuableItemSlot;
import com.ashley.ceconomy.trades.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/** Real event-bus, menu, packet and native-NBT regressions; excluded from release jars. */
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid="ceconomy", bus=EventBusSubscriber.Bus.MOD)
public final class EconomyFixGameTests {
    @SubscribeEvent public static void register(RegisterGameTestsEvent event) {
        if (!Boolean.getBoolean("ceconomy.tradeTests")) return;
        for (var method : EconomyFixGameTests.class.getDeclaredMethods())
            if (method.isAnnotationPresent(GameTest.class)) event.register(method);
    }
    private record Mock(ServerPlayer player, List<Packet<?>> sent) {}
    private static Mock mock(GameTestHelper h) {
        var profile = new GameProfile(UUID.randomUUID(), "economy-fix-test");
        var player = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), profile, ClientInformation.createDefault());
        List<Packet<?>> sent = new ArrayList<>();
        player.connection = new ServerGamePacketListenerImpl(h.getLevel().getServer(), new Connection(PacketFlow.SERVERBOUND),
                player, CommonListenerCookie.createInitial(profile, false)) {
            @Override public void send(Packet<?> packet) { sent.add(packet); }
            @Override public void send(Packet<?> packet, net.minecraft.network.PacketSendListener listener) { sent.add(packet); }
            @Override public boolean hasChannel(net.minecraft.resources.ResourceLocation id) { return false; }
        };
        player.setPos(h.absolutePos(new BlockPos(1,1,1)).getCenter());
        return new Mock(player, sent);
    }
    private static IPayloadContext context(ServerPlayer player) {
        return (IPayloadContext) Proxy.newProxyInstance(IPayloadContext.class.getClassLoader(), new Class<?>[]{IPayloadContext.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("player")) return player;
                    if (method.getName().equals("enqueueWork")) {
                        try { ((Runnable) args[0]).run(); return CompletableFuture.completedFuture(null); }
                        catch (Throwable error) { throw new AssertionError("Packet work failed", error); }
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
    }
    private static List<ItemEntity> drops(GameTestHelper h, BlockPos pos) {
        return h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2));
    }
    @GameTest(templateNamespace="minecraft",template="bastion/mobs/empty")
    public static void copyHandCommandPreservesAllItemDataAndNormalizesCount(GameTestHelper h) throws Exception {
        var fixture = mock(h);
        var player = fixture.player();
        var dispatcher = h.getLevel().getServer().getCommands().getDispatcher();
        var source = player.createCommandSourceStack().withPermission(2);
        String command = "ceconomy trades copyhand";
        var registries = h.getLevel().registryAccess();
        var pickaxe = LegacyTradeItem.parse("prison_pickaxe", """
                {components: {"minecraft:lore": ['{"extra":[{"color":"green","text":"A pickaxe to help you get out of prison."}],"text":""}'], "minecraft:custom_name": '{"extra":["Prison Pickaxe"],"text":""}'}, count: 1, id: "minecraft:wooden_pickaxe"}
                """, registries);
        pickaxe.set(DataComponents.DAMAGE, 23);
        pickaxe.remove(DataComponents.ATTRIBUTE_MODIFIERS);
        var chips = new ItemStack(Items.DIAMOND, 64);
        chips.set(DataComponents.CUSTOM_NAME, Component.literal("The Hearts™ \"Black\" chips"));
        chips.set(DataComponents.CUSTOM_DATA, CustomData.of(TagParser.parseTag(
                "{OwnerID:[I;-1123682231,1074610727,-1298647600,1504857594],OwnerName:\"The Hearts™\",nested:{values:[1,2,3]}}")));
        var wallet = new ItemStack(ItemRegistry.WALLET.get());
        wallet.set(DataComponentRegistry.WALLET_CURRENCY.get(), 1234567L);

        for (ItemStack held : List.of(pickaxe, chips, wallet)) {
            player.setItemInHand(InteractionHand.MAIN_HAND, held);
            ItemStack before = held.copy();
            fixture.sent().clear();
            int result = dispatcher.execute(command, source);
            h.assertTrue(result == 1, "Copy command failed for " + held.getItem() + ": " + fixture.sent().stream()
                    .filter(ClientboundSystemChatPacket.class::isInstance).map(ClientboundSystemChatPacket.class::cast)
                    .map(packet -> packet.content().toString()).toList());
            var copy = fixture.sent().stream().filter(ClientboundSystemChatPacket.class::isInstance)
                    .map(ClientboundSystemChatPacket.class::cast).map(packet -> packet.content().getStyle().getClickEvent())
                    .filter(Objects::nonNull).findFirst().orElseThrow(() -> new AssertionError("Missing clickable copy message"));
            h.assertValueEqual(copy.getAction(), ClickEvent.Action.COPY_TO_CLIPBOARD, "Chat action does not copy to clipboard");
            ItemStack restored = LegacyTradeItem.parse("exported", copy.getValue(), registries);
            h.assertValueEqual(restored.getCount(), 1, "Copied quantity was not normalized to one");
            h.assertTrue(ItemStack.isSameItemSameComponents(before, restored), "Export lost item components");
            h.assertTrue(ItemStack.matches(before, player.getMainHandItem()), "Export changed the held stack");
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        fixture.sent().clear();
        h.assertValueEqual(dispatcher.execute(command, source), 0, "Empty hand was exported");
        h.assertTrue(fixture.sent().stream().filter(ClientboundSystemChatPacket.class::isInstance)
                .map(ClientboundSystemChatPacket.class::cast)
                .noneMatch(packet -> packet.content().getStyle().getClickEvent() != null), "Empty hand offered a clipboard export");
        try {
            dispatcher.execute(command, source.withPermission(1));
            h.fail("Non-operator could use copyhand");
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException expected) { }
        try {
            dispatcher.execute(command, h.getLevel().getServer().createCommandSourceStack());
            h.fail("Console could export a nonexistent held item");
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException expected) { }
        h.succeed();
    }
    @GameTest(templateNamespace="minecraft",template="bastion/mobs/empty")
    public static void walletWithdrawalsUseStableIdsAndRejectStalePrices(GameTestHelper h) {
        var p = mock(h).player();
        var wallet = new ItemStack(ItemRegistry.WALLET.get());
        p.getInventory().setItem(0, wallet);
        var menu = new WalletScreenHandler(1, p.getInventory(), wallet);
        p.containerMenu = menu;
        menu.getCurrencyInventory().setCurrency(1000);
        var previous = ValuableItemReloadListener.getValuableItems();
        try {
            var gold = new ValuableItem("minecraft:gold_nugget", 10, true);
            ValuableItemReloadListener.setValuableItems(List.of(gold));
            // Inserting a cheaper output changes every old numeric index.
            ValuableItemReloadListener.setValuableItems(List.of(gold, new ValuableItem("minecraft:iron_nugget", 1, true)));
            new WalletWithdrawPacket("minecraft:gold_nugget", 10, 2).handle(context(p));
            h.assertValueEqual(menu.getCurrencyInventory().getCurrency(), 980L, "Wrong withdrawal cost after reorder");
            h.assertValueEqual(com.ashley.ceconomy.api.helper.InventoryHelper.countItems(p.getInventory(), Items.GOLD_NUGGET), 2, "Wrong item after reorder");
            h.assertValueEqual(com.ashley.ceconomy.api.helper.InventoryHelper.countItems(p.getInventory(), Items.IRON_NUGGET), 0, "Index selected another output");
            ValuableItemReloadListener.setValuableItems(List.of(new ValuableItem("minecraft:gold_nugget", 20, true)));
            new WalletWithdrawPacket("minecraft:gold_nugget", 10, 2).handle(context(p));
            new WalletWithdrawPacket("minecraft:gold_nugget", 0, 2).handle(context(p));
            new WalletWithdrawPacket("minecraft:gold_nugget", 20, 0).handle(context(p));
            new WalletWithdrawPacket("minecraft:gold_nugget", 20, 577).handle(context(p));
            new WalletWithdrawPacket("minecraft:gold_nugget", 20, 100).handle(context(p));
            ValuableItemReloadListener.setValuableItems(List.of(new ValuableItem("minecraft:gold_nugget", Long.MAX_VALUE, true)));
            new WalletWithdrawPacket("minecraft:gold_nugget", Long.MAX_VALUE, 2).handle(context(p));
            ValuableItemReloadListener.setValuableItems(List.of(new ValuableItem("minecraft:gold_nugget", 10, false)));
            new WalletWithdrawPacket("minecraft:gold_nugget", 10, 2).handle(context(p));
            ValuableItemReloadListener.setValuableItems(List.of());
            new WalletWithdrawPacket("minecraft:gold_nugget", 10, 2).handle(context(p));
            h.assertValueEqual(menu.getCurrencyInventory().getCurrency(), 980L, "Rejected request spent funds");
            h.assertValueEqual(com.ashley.ceconomy.api.helper.InventoryHelper.countItems(p.getInventory(), Items.GOLD_NUGGET), 2, "Rejected request minted items");
        } finally { ValuableItemReloadListener.setValuableItems(previous); }
        h.succeed();
    }
    @GameTest(templateNamespace="minecraft",template="bastion/mobs/empty")
    public static void canceledAndSuccessfulBankBreaks(GameTestHelper h) {
        var p=mock(h).player();var rel=new BlockPos(1,1,1);h.setBlock(rel,BlockRegistry.BANK.get());
        BankBlockEntity bank=h.getBlockEntity(rel);var pos=bank.getBlockPos();bank.setSecurityOwner(p.getUUID(),"owner");
        bank.getCurrencyInventory().setCurrency(1234);
        h.assertFalse(p.gameMode.destroyBlock(pos),"Funded bank removed");
        h.assertValueEqual(bank.getCurrencyInventory().getCurrency(),1234L,"Canceled break changed balance");
        h.assertTrue(drops(h,pos).isEmpty(),"Canceled funded break minted drops");
        bank.getCurrencyInventory().setCurrency(0);
        h.assertFalse(mock(h).player().gameMode.destroyBlock(pos),"Unauthorized bank removed");
        h.assertTrue(drops(h,pos).isEmpty(),"Unauthorized break minted drops");
        Consumer<BlockEvent.BreakEvent> late=e->{if(e.getPos().equals(pos)) e.setCanceled(true);};
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,late);
        try { h.assertFalse(p.gameMode.destroyBlock(pos),"Late cancellation ignored"); }
        finally { NeoForge.EVENT_BUS.unregister(late); }
        h.assertTrue(drops(h,pos).isEmpty(),"Late cancellation minted drops");
        bank.inventory.setStackInSlot(0,new ItemStack(ItemRegistry.WALLET.get()));
        h.assertTrue(p.gameMode.destroyBlock(pos),"Empty owner bank did not break");
        h.assertTrue(h.getLevel().getBlockState(pos).isAir(),"Successful break kept block");
        h.assertValueEqual(drops(h,pos).stream().filter(e->e.getItem().is(BlockRegistry.BANK_ITEM.get())).mapToInt(e->e.getItem().getCount()).sum(),1,"Successful break duplicated bank item");
        h.assertValueEqual(drops(h,pos).stream().filter(e->e.getItem().is(ItemRegistry.WALLET.get())).mapToInt(e->e.getItem().getCount()).sum(),1,"Successful break lost/duplicated contents");
        h.succeed();
    }
    @GameTest(templateNamespace="minecraft",template="bastion/mobs/empty")
    public static void fundedBankRequiresCreativeShiftToBreak(GameTestHelper h) {
        var player = mock(h).player();
        var relative = new BlockPos(1, 1, 1);
        h.setBlock(relative, BlockRegistry.BANK.get());
        BankBlockEntity bank = h.getBlockEntity(relative);
        var pos = bank.getBlockPos();
        bank.setSecurityOwner(player.getUUID(), "owner");
        bank.getCurrencyInventory().setCurrency(1234);

        for (var mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
            player.setGameMode(mode);
            for (boolean shift : new boolean[]{false, true}) {
                player.setShiftKeyDown(shift);
                boolean expectedDenial = mode != GameType.CREATIVE || !shift;
                var click = NeoForge.EVENT_BUS.post(new PlayerInteractEvent.LeftClickBlock(
                        player, pos, Direction.UP, PlayerInteractEvent.LeftClickBlock.Action.START));
                h.assertValueEqual(click.isCanceled(), expectedDenial,
                        "Wrong funded bank left-click result for " + mode + ", shift=" + shift);
                var breaking = NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(
                        h.getLevel(), pos, bank.getBlockState(), player));
                h.assertValueEqual(breaking.isCanceled(), expectedDenial,
                        "Wrong funded bank break result for " + mode + ", shift=" + shift);
            }
        }

        player.setShiftKeyDown(false);
        h.assertFalse(player.gameMode.destroyBlock(pos), "Releasing Shift still allowed a funded creative break");
        h.assertValueEqual(bank.getCurrencyInventory().getCurrency(), 1234L, "Denied break changed bank funds");
        h.assertTrue(drops(h, pos).isEmpty(), "Denied break spawned drops");
        player.setShiftKeyDown(true);
        h.assertTrue(player.gameMode.destroyBlock(pos), "Creative Shift break did not remove the funded bank");
        h.assertTrue(h.getLevel().getBlockState(pos).isAir(), "Creative Shift break kept the block");
        h.assertTrue(drops(h, pos).isEmpty(), "Creative Shift break spawned a funded bank item");
        h.succeed();
    }
    @GameTest(templateNamespace="minecraft",template="bastion/mobs/empty")
    public static void enderBankPacketsConserveFullPartialAndSuccessfulTransfers(GameTestHelper h) {
        var p=mock(h).player();var rel=new BlockPos(1,1,1);h.setBlock(rel,BlockRegistry.ENDER_BANK.get());
        EnderBankBlockEntity block=h.getBlockEntity(rel);var menu=new EnderBankScreenHandler(1,p.getInventory(),block);p.containerMenu=menu;
        var wallet=new ItemStack(ItemRegistry.WALLET.get());menu.getSlot(0).set(wallet);
        var w=((com.ashley.ceconomy.item.WalletItem)ItemRegistry.WALLET.get()).getCurrencyInventory(wallet);var bank=menu.getEnderCurrencyInventory();var ctx=context(p);
        long cap=bank.getCurrencyCapacity();
        w.setCurrency(100);bank.setCurrency(cap);new EnderBankDepositPacket(50).handle(ctx);
        h.assertValueEqual(w.getCurrency(),100L,"Full destination destroyed wallet funds");
        bank.setCurrency(cap-20);new EnderBankDepositPacket(50).handle(ctx);
        h.assertValueEqual(w.getCurrency(),80L,"Partial deposit did not preserve remainder");h.assertValueEqual(bank.getCurrency(),cap,"Partial deposit wrong credit");
        bank.setCurrency(0);new EnderBankDepositPacket(30).handle(ctx);
        h.assertValueEqual(w.getCurrency(),50L,"Successful deposit wrong debit");h.assertValueEqual(bank.getCurrency(),30L,"Successful deposit wrong credit");
        new EnderBankDepositPacket(-1).handle(ctx);new EnderBankWithdrawPacket(0).handle(ctx);
        h.assertValueEqual(w.getCurrency(),50L,"Invalid request changed wallet");h.assertValueEqual(bank.getCurrency(),30L,"Invalid request changed bank");
        w.setCurrency(w.getCurrencyCapacity());bank.setCurrency(100);new EnderBankWithdrawPacket(50).handle(ctx);
        h.assertValueEqual(bank.getCurrency(),100L,"Full wallet destroyed bank funds");
        w.setCurrency(w.getCurrencyCapacity()-20);new EnderBankWithdrawPacket(50).handle(ctx);
        h.assertValueEqual(bank.getCurrency(),80L,"Partial withdrawal wrong debit");h.assertValueEqual(w.getCurrency(),w.getCurrencyCapacity(),"Partial withdrawal wrong credit");
        w.setCurrency(0);new EnderBankWithdrawPacket(30).handle(ctx);
        h.assertValueEqual(bank.getCurrency(),50L,"Successful withdrawal wrong debit");h.assertValueEqual(w.getCurrency(),30L,"Successful withdrawal wrong credit");
        new EnderBankWithdrawPacket(Long.MAX_VALUE).handle(ctx);
        h.assertValueEqual(bank.getCurrency(),0L,"Oversized request failed to cap at source");h.assertValueEqual(w.getCurrency(),80L,"Oversized request lost funds");
        p.containerMenu=p.inventoryMenu;new EnderBankDepositPacket(10).handle(ctx);
        h.assertValueEqual(w.getCurrency(),80L,"Closed menu accepted transaction");h.succeed();
    }
    @GameTest(templateNamespace="minecraft",template="bastion/mobs/empty")
    public static void gateNativeReloadReconcilesPower(GameTestHelper h) {
        var rel=new BlockPos(1,1,1);h.setBlock(rel,BlockRegistry.CURRENCY_NETWORK_GATE.get());
        CurrencyNetworkGateBlockEntity gate=h.getBlockEntity(rel);var pos=gate.getBlockPos();var level=h.getLevel();
        var saved=gate.saveWithFullMetadata(level.registryAccess());
        var disconnected=gate.getBlockState().setValue(CurrencyNetworkGateBlock.CONNECTED,false);level.setBlock(pos,disconnected,3);
        gate.setRemoved();var restored=(CurrencyNetworkGateBlockEntity)BlockEntity.loadStatic(pos,disconnected,saved,level.registryAccess());level.setBlockEntity(restored);
        CurrencyNetworkGateBlockEntity.tick(level,pos,disconnected,restored);
        h.assertTrue(level.getBlockState(pos).getValue(CurrencyNetworkGateBlock.CONNECTED),"Unpowered reload stayed disconnected");
        level.setBlock(pos.above(),Blocks.REDSTONE_BLOCK.defaultBlockState(),3);
        saved=restored.saveWithFullMetadata(level.registryAccess());restored.setRemoved();
        restored=(CurrencyNetworkGateBlockEntity)BlockEntity.loadStatic(pos,level.getBlockState(pos),saved,level.registryAccess());level.setBlockEntity(restored);
        CurrencyNetworkGateBlockEntity.tick(level,pos,level.getBlockState(pos),restored);
        h.assertFalse(level.getBlockState(pos).getValue(CurrencyNetworkGateBlock.CONNECTED),"Powered reload stayed connected");
        level.setBlock(pos.above(),Blocks.AIR.defaultBlockState(),3);CurrencyNetworkGateBlockEntity.tick(level,pos,level.getBlockState(pos),restored);
        h.assertTrue(level.getBlockState(pos).getValue(CurrencyNetworkGateBlock.CONNECTED),"Power removal did not reconnect");h.succeed();
    }
    @GameTest(templateNamespace="minecraft",template="bastion/mobs/empty")
    public static void loginEventSendsValuableCatalog(GameTestHelper h) {
        var mock=mock(h);NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(mock.player()));
        var packets=mock.sent().stream().filter(p->p instanceof ClientboundCustomPayloadPacket c && c.payload() instanceof ValuableItemsPacket).toList();
        h.assertValueEqual(packets.size(),1,"Login catalog listener absent or registered twice");
        var packet=(ValuableItemsPacket)((ClientboundCustomPayloadPacket)packets.getFirst()).payload();
        var buf=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try { ValuableItemsPacket.encode(buf,packet);h.assertValueEqual(buf.readInt(),ValuableItemReloadListener.getValuableItems().size(),"Login catalog incomplete"); }
        finally { buf.release(); }h.succeed();
    }
    @GameTest(templateNamespace="minecraft",template="bastion/mobs/empty")
    public static void datapackSyncEventSendsCurrentValuableCatalog(GameTestHelper h) {
        var mock = mock(h);
        var previous = ValuableItemReloadListener.getValuableItems();
        try {
            ValuableItemReloadListener.setValuableItems(List.of(new ValuableItem("minecraft:gold_nugget", 25, true)));
            NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.OnDatapackSyncEvent(
                    h.getLevel().getServer().getPlayerList(), mock.player()));
            var packets = mock.sent().stream().filter(p -> p instanceof ClientboundCustomPayloadPacket c
                    && c.payload() instanceof ValuableItemsPacket).toList();
            h.assertValueEqual(packets.size(), 1, "Datapack synchronization listener absent or duplicated");
            var packet = (ValuableItemsPacket) ((ClientboundCustomPayloadPacket) packets.getFirst()).payload();
            var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                ValuableItemsPacket.encode(buf, packet);
                h.assertValueEqual(buf.readInt(), 1, "Catalog size not refreshed");
                h.assertValueEqual(buf.readUtf(100), "minecraft:gold_nugget", "Wrong catalog item");
                h.assertValueEqual(buf.readLong(), 25L, "Catalog value not refreshed");
            } finally { buf.release(); }
        } finally { ValuableItemReloadListener.setValuableItems(previous); }
        h.succeed();
    }
    @GameTest(templateNamespace="minecraft",template="bastion/mobs/empty")
    public static void disabledLocalSecurityStillHonorsExternalDenial(GameTestHelper h) {
        var p=h.makeMockPlayer(GameType.SURVIVAL);var owner=UUID.randomUUID();var rel=new BlockPos(1,1,1);h.setBlock(rel,BlockRegistry.BANK.get());
        BankBlockEntity bank=h.getBlockEntity(rel);bank.setSecurityOwner(owner,"owner");var flag=CEconomyConfig.COMMON.securitySystem;boolean old=flag.get();
        ExternalSecurityRegistry.register(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("ceconomy","fix_security_"+UUID.randomUUID()),new ExternalSecurityProvider(){
            @Override public SecurityDecision checkAccess(net.minecraft.world.entity.player.Player player,net.minecraft.world.level.Level level,BlockPos pos,ISecuredBlock secured,SecurityAction action){
                return secured==bank && action==SecurityAction.BREAK ? SecurityDecision.DENY : SecurityDecision.PASS;
            }});
        try {flag.set(false);for(var action:SecurityAction.values())h.assertValueEqual(SecurityHelper.canAccess(p,bank,action),action!=SecurityAction.BREAK,"Disabled security failed action "+action);
            flag.set(true);h.assertFalse(SecurityHelper.canAccess(p,bank,SecurityAction.CONFIGURE),"Enabled security lost owner restriction");}
        finally {flag.set(old);}h.succeed();
    }
    @GameTest(templateNamespace="minecraft",template="bastion/mobs/empty")
    public static void broadcastUsesFixedLinkedAndDynamicPrices(GameTestHelper h) {
        var post=new TradingPostBlockEntity(h.absolutePos(new BlockPos(1,1,1)),BlockRegistry.TRADING_POST.get().defaultBlockState());
        post.setTradeStack(new ItemStack(Items.DIAMOND));post.setTradePrice(40);
        h.assertTrue(post.getBroadcastMessage().endsWith(CurrencyHelper.formatCurrency(40,true).getString()),"Fixed broadcast stale");
        post.setFileKey("fix-test");var row=new TradeRow("fix-test",false,true,"minecraft:diamond",1,true,100,200,10,5);
        post.applyDefinition(new TradeCatalog.Definition(row,new ItemStack(Items.DIAMOND)));post.onSuccessfulTrade(2);
        h.assertTrue(post.getBroadcastMessage().endsWith(CurrencyHelper.formatCurrency(120,true).getString()),"Linked dynamic broadcast stale");
        for(int i=0;i<1200;i++)post.getPriceState().tick();
        h.assertTrue(post.getBroadcastMessage().endsWith(CurrencyHelper.formatCurrency(115,true).getString()),"Recovery broadcast stale");h.succeed();
    }
    @GameTest(templateNamespace="minecraft",template="bastion/mobs/empty")
    public static void walletTransfersRetainSourceAndLockOpenWallet(GameTestHelper h) {
        var p=mock(h).player();var open=new ItemStack(ItemRegistry.WALLET.get());var other=new ItemStack(ItemRegistry.WALLET.get());
        p.getInventory().setItem(0,open);p.getInventory().setItem(9,other);var menu=new WalletScreenHandler(1,p.getInventory(),open);p.containerMenu=menu;
        var source=((com.ashley.ceconomy.item.WalletItem)ItemRegistry.WALLET.get()).getCurrencyInventory(other);var target=menu.getCurrencyInventory();source.setCurrency(100);target.setCurrency(target.getCurrencyCapacity()-30);
        h.assertFalse(menu.getSlot(0).mayPlace(open),"Open wallet accepted as its own source");h.assertTrue(menu.getSlot(0).mayPlace(other),"Other wallet rejected");
        menu.quickMoveStack(p,1);
        other=menu.getSlot(0).getItem();source=((com.ashley.ceconomy.item.WalletItem)other.getItem()).getCurrencyInventory(other);
        h.assertValueEqual(target.getCurrency(),target.getCurrencyCapacity(),"Partial transfer wrong credit");h.assertValueEqual(source.getCurrency(),70L,"Partial source remainder lost");
        h.assertTrue(other.is(ItemRegistry.WALLET.get()) && other.getCount()==1,"Source wallet consumed");
        target.setCurrency(0);menu.getSlot(0).set(other);h.assertValueEqual(source.getCurrency(),0L,"Source not emptied");h.assertValueEqual(target.getCurrency(),70L,"Source funds duplicated");h.assertValueEqual(other.getCount(),1,"Empty wallet consumed");
        menu.quickMoveStack(p,28);h.assertTrue(p.getInventory().getItem(0)==open,"Open wallet shifted into itself");
        menu.clicked(1,0,ClickType.SWAP,p);h.assertTrue(p.getInventory().getItem(0)==open,"Number-key swap moved open wallet");
        menu.removed(p);h.assertValueEqual(com.ashley.ceconomy.api.helper.InventoryHelper.countItems(p.getInventory(),ItemRegistry.WALLET.get()),2,"Source wallet not returned exactly once");h.succeed();
    }
    @GameTest(templateNamespace="minecraft",template="bastion/mobs/empty")
    public static void emptyCatalogAndClientSlotSyncAreSafe(GameTestHelper h) {
        h.assertTrue(ValuableItemHelper.walletOutputStack(List.of(),0).isEmpty(),"Empty output catalog unsafe");
        var list=ValuableItemHelper.getWalletOutputItemList();h.assertTrue(ValuableItemHelper.walletOutputStack(list,-1).isEmpty(),"Negative selection unsafe");
        h.assertTrue(ValuableItemHelper.walletOutputStack(list,list.size()).isEmpty(),"Stale selection unsafe");
        var currency=new BlockCurrencyInventory(100);var c=new SimpleContainer(1);var coins=new ItemStack(ItemRegistry.COPPER_COIN.get(),10);
        new ValuableItemSlot(c,0,0,0,currency,ItemStack.EMPTY,false).set(coins);
        h.assertValueEqual(currency.getCurrency(),0L,"Client sync minted balance");h.assertValueEqual(coins.getCount(),10,"Client sync consumed coins");h.succeed();
    }
    @GameTest(templateNamespace="minecraft",template="bastion/mobs/empty")
    public static void releasedOwnershipSurvivesNativeReload(GameTestHelper h) {
        var level=h.getLevel();var owner=UUID.randomUUID();
        for(var block:List.of(BlockRegistry.BANK.get(),BlockRegistry.TRADING_POST.get())) {
            var pos=h.absolutePos(new BlockPos(1,1,1));level.setBlock(pos,block.defaultBlockState(),3);var entity=level.getBlockEntity(pos);var secured=(ISecuredBlock)entity;
            secured.setSecurityOwner(owner,"old tenant");var saved=entity.saveWithFullMetadata(level.registryAccess());
            entity=BlockEntity.loadStatic(pos,entity.getBlockState(),saved,level.registryAccess());level.setBlockEntity(entity);secured=(ISecuredBlock)entity;
            secured.setSecurityOwner(null,"");saved=entity.saveWithFullMetadata(level.registryAccess());entity.setRemoved();h.assertTrue(entity.isRemoved(),"Bank shadows native removed state");
            entity=BlockEntity.loadStatic(pos,block.defaultBlockState(),saved,level.registryAccess());
            h.assertTrue(((ISecuredBlock)entity).getSecurityProfile().getOwnerID()==null,"Released owner resurrected");
            h.assertValueEqual(((ISecuredBlock)entity).getSecurityProfile().getOwnerName(),"","Released owner name resurrected");
        }h.succeed();
    }
}

