package com.ashley.ceconomy.gametest;

import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.ceconomy.packet.*;
import com.ashley.ceconomy.registry.BlockRegistry;
import com.ashley.ceconomy.screen.handler.EditTradeScreenHandler;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.*;
import net.minecraft.server.network.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import java.lang.reflect.Proxy;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid="ceconomy", bus=EventBusSubscriber.Bus.MOD)
public final class TradeStackPacketGameTests {
    @SubscribeEvent public static void register(RegisterGameTestsEvent event) {
        if (!Boolean.getBoolean("ceconomy.tradeTests")) return;
        for (var method : TradeStackPacketGameTests.class.getDeclaredMethods())
            if (method.isAnnotationPresent(GameTest.class)) event.register(method);
    }
    private static ItemStack variant() {
        var stack = new ItemStack(Items.PAPER, 7);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Blue Variant"));
        var data = new CompoundTag(); data.putString("Variant", "blue");
        data.putString("Quality", "PREMIUM"); data.putInt("Schema", 1);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        return stack;
    }
    private static <T> T roundTrip(GameTestHelper h, StreamCodec<? super RegistryFriendlyByteBuf,T> codec, T packet) {
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
        try { codec.encode(buf, packet); T decoded = codec.decode(buf);
            h.assertValueEqual(buf.readableBytes(), 0, "Packet trailing bytes"); return decoded;
        } finally { buf.release(); }
    }
    private static ItemStack selected(Object packet) {
        try { var field = packet.getClass().getDeclaredField("tradeStack"); field.setAccessible(true);
            return (ItemStack) field.get(packet);
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void componentSelectionsSurviveBothPacketDirections(GameTestHelper h) {
        for (var stack : new ItemStack[]{variant(), new ItemStack(Items.DIRT), ItemStack.EMPTY}) {
            var c2s = roundTrip(h, TradingPostSetTradeStackC2SPacket.STREAM_CODEC,
                    new TradingPostSetTradeStackC2SPacket(BlockPos.ZERO, stack));
            var s2c = roundTrip(h, TradingPostSetTradeStackS2CPacket.STREAM_CODEC,
                    new TradingPostSetTradeStackS2CPacket(BlockPos.ZERO, stack));
            h.assertTrue(ItemStack.matches(stack, selected(c2s)), "C2S lost selected components/count");
            h.assertTrue(ItemStack.matches(stack, selected(s2c)), "S2C lost selected components/count");
        }
        h.succeed();
    }
    private static ServerPlayer player(GameTestHelper h) {
        var profile = new GameProfile(UUID.randomUUID(), "trade-stack-test");
        var player = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), profile, ClientInformation.createDefault());
        player.connection = new ServerGamePacketListenerImpl(h.getLevel().getServer(), new Connection(PacketFlow.SERVERBOUND),
                player, CommonListenerCookie.createInitial(profile, false)) {
            @Override public void send(Packet<?> packet) {}
        };
        return player;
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
    public static void selectionSurvivesServerEditCloseSaveAndReopen(GameTestHelper h) {
        h.setBlock(new BlockPos(1,1,1), BlockRegistry.TRADING_POST.get());
        TradingPostBlockEntity post = h.getBlockEntity(new BlockPos(1,1,1));
        var player = player(h); player.setPos(post.getBlockPos().getCenter());
        post.setSecurityOwner(player.getUUID(), "owner");
        player.containerMenu = new EditTradeScreenHandler(1, player.getInventory(), post);
        var packet = roundTrip(h, TradingPostSetTradeStackC2SPacket.STREAM_CODEC,
                new TradingPostSetTradeStackC2SPacket(post.getBlockPos(), variant()));
        packet.handle(context(player));
        h.assertTrue(ItemStack.matches(post.getTradeStack(), variant().copyWithCount(1)), "Server edit lost components");
        player.containerMenu.removed(player); player.containerMenu = player.inventoryMenu;
        var saved = post.saveWithFullMetadata(h.getLevel().registryAccess());
        var restored = new TradingPostBlockEntity(post.getBlockPos(), post.getBlockState());
        restored.loadAdditional(saved, h.getLevel().registryAccess());
        var reopened = new EditTradeScreenHandler(2, player.getInventory(), restored);
        h.assertTrue(ItemStack.matches(reopened.getTradingPost().getTradeStack(), variant().copyWithCount(1)), "Save/reopen lost components");
        h.succeed();
    }
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void selectedComponentsDoNotBypassEditorAuthorization(GameTestHelper h) {
        h.setBlock(new BlockPos(1,1,1), BlockRegistry.TRADING_POST.get());
        TradingPostBlockEntity post = h.getBlockEntity(new BlockPos(1,1,1));
        var player = player(h); player.setPos(post.getBlockPos().getCenter());
        post.setSecurityOwner(player.getUUID(), "owner"); post.setTradeStack(new ItemStack(Items.DIRT));
        var packet = roundTrip(h, TradingPostSetTradeStackC2SPacket.STREAM_CODEC,
                new TradingPostSetTradeStackC2SPacket(post.getBlockPos(), variant()));
        packet.handle(context(player));
        h.assertTrue(post.getTradeStack().is(Items.DIRT), "No-menu edit accepted");
        player.containerMenu = new EditTradeScreenHandler(1, player.getInventory(), post);
        player.setPos(post.getBlockPos().getCenter().add(20,0,0)); packet.handle(context(player));
        h.assertTrue(post.getTradeStack().is(Items.DIRT), "Distant edit accepted");
        player.setPos(post.getBlockPos().getCenter()); post.setSecurityOwner(UUID.randomUUID(), "other");
        packet.handle(context(player));
        h.assertTrue(post.getTradeStack().is(Items.DIRT), "Unauthorized edit accepted");
        h.succeed();
    }
}
