package com.ashley.ceconomy.gametest;

import com.ashley.ceconomy.api.trade.*;
import com.ashley.ceconomy.block.entity.*;
import com.ashley.ceconomy.registry.*;
import com.ashley.ceconomy.screen.handler.BulkTradeScreenHandler;
import com.ashley.ceconomy.trades.TradeRow;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.*;

/** Opt-in integrated-client fixture; this source set is excluded from release JARs. */
@EventBusSubscriber(modid="ceconomy")
public final class InteractiveGuiFixture {
    private record Pending(ServerPlayer player, long tick, Runnable action) {}
    private static Long originalWalletCapacity;
    private static final List<Pending> pending = new ArrayList<>();
    private static final ResourceLocation PROVIDER = ResourceLocation.fromNamespaceAndPath("ceconomy", "interactive_gui");
    private static boolean enabled() { return Boolean.getBoolean("ceconomy.interactiveGuiTests"); }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (enabled() && event.getEntity() instanceof ServerPlayer player) {
            prepare(player, "dynamic");
            // Initial world/chunk delivery takes longer than switching an already loaded fixture.
            pending.replaceAll(action -> action.player == player
                    ? new Pending(player, player.server.overworld().getGameTime() + 100, action.action) : action);
        }
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent event) {
        if (!enabled()) return;
        var root = Commands.literal("cegui").requires(source -> source.hasPermission(2));
        for (String mode : List.of("dynamic", "matching", "overflow", "sets", "finder", "wallet_capacity", "wallet_sale", "wallet_spare", "wallet_purchase"))
            root.then(Commands.literal(mode).executes(context -> { prepare(context.getSource().getPlayerOrException(), mode); return 1; }));
        root.then(Commands.literal("audit").executes(context -> {
            var player = context.getSource().getPlayerOrException();
            var wallet = com.ashley.ceconomy.api.currency.CurrencyHelper.getCurrentWallet(player);
            long balance = wallet.getOrDefault(DataComponentRegistry.WALLET_CURRENCY, 0L);
            System.out.println("GUI_AUDIT balance=" + balance + " capacity=" + com.ashley.ceconomy.config.CEconomyConfig.COMMON.walletCurrencyCapacity.get()
                    + " inventory=" + player.getInventory().items + " carried=" + player.containerMenu.getCarried());
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                var item = player.getInventory().getItem(slot);
                if (item.getItem() instanceof com.ashley.ceconomy.item.WalletItem)
                    System.out.println("GUI_WALLET slot=" + slot + " balance=" + item.getOrDefault(DataComponentRegistry.WALLET_CURRENCY, 0L));
            }
            var origin = new BlockPos(0, 120, 0);
            if (player.level().getBlockEntity(origin) instanceof TradingPostBlockEntity post)
                System.out.println("GUI_POST stock=" + post.getItems() + " price=" + post.getTradePrice());
            if (player.level().getBlockEntity(origin.east()) instanceof BankBlockEntity bank)
                System.out.println("GUI_BANK balance=" + bank.getCurrencyInventory().getCurrency());
            return 1;
        }));
        event.getDispatcher().register(root);
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (!enabled()) return;
        var ready = pending.stream().filter(p -> p.player.server == event.getServer()
                && p.tick <= event.getServer().overworld().getGameTime()).toList();
        pending.removeAll(ready);
        for (var action : ready) action.action.run();
    }
    private static void prepare(ServerPlayer player, String mode) {
        if (originalWalletCapacity == null) originalWalletCapacity = com.ashley.ceconomy.config.CEconomyConfig.COMMON.walletCurrencyCapacity.get();
        com.ashley.ceconomy.config.CEconomyConfig.COMMON.walletCurrencyCapacity.set(originalWalletCapacity);
        player.closeContainer(); player.setGameMode(GameType.SURVIVAL);
        player.getInventory().selected = 0;
        var level = player.serverLevel();
        var origin = new BlockPos(0, 120, 0);
        for (int x = -3; x <= 18; x++) for (int z = -3; z <= 6; z++) {
            level.setBlockAndUpdate(origin.offset(x, -1, z), Blocks.STONE.defaultBlockState());
            for (int y = 0; y <= 3; y++) level.setBlockAndUpdate(origin.offset(x, y, z), Blocks.AIR.defaultBlockState());
        }
        player.teleportTo(level, 0.5, 120, 2.5, 180, 15);
        player.getInventory().clearContent();
        player.getInventory().setItem(0, new ItemStack(ItemRegistry.WALLET.get()));
        level.setBlockAndUpdate(origin, BlockRegistry.TRADING_POST.get().defaultBlockState());
        level.setBlockAndUpdate(origin.east(), BlockRegistry.BANK.get().defaultBlockState());
        var post = (TradingPostBlockEntity) level.getBlockEntity(origin);
        var bank = (BankBlockEntity) level.getBlockEntity(origin.east());
        post.setSecurityOwner(player.getUUID(), "GUI fixture"); bank.setSecurityOwner(player.getUUID(), "GUI fixture");
        post.setTradeStack(new ItemStack(Items.PAPER)); post.setTradeAmount(1); post.setTradePrice(100);
        post.setBuyMode(true); post.setAdminMode(true);
        bank.getCurrencyInventory().setCurrency(10000);
        player.getInventory().setItem(9, new ItemStack(Items.PAPER, 64));
        player.getInventory().setItem(10, new ItemStack(Items.PAPER, 64));
        if (mode.equals("dynamic") || mode.equals("sets")) {
            int amount = mode.equals("sets") ? 4 : 1;
            post.setTradeAmount(amount); post.getPriceState().reset();
            post.getPriceState().configure(new TradeRow("gui", true, true, "minecraft:paper", amount, true, 100, 1, 1, 0));
        } else if (mode.equals("matching") || mode.equals("overflow")) {
            boolean overflow = mode.equals("overflow");
            TradeMatchRegistry.unregister(PROVIDER);
            TradeMatchRegistry.register(PROVIDER, new NamedItemPriceProvider(overflow ? Map.of("Overflow", TradeRow.MAX_PRICE)
                    : Map.of("Alpha", 20L, "Beta", 10L)));
            post.setMatchBinding(new TradeMatchBinding(PROVIDER, TradeMatchBinding.PartialPolicy.ALL_OR_NOTHING, new CompoundTag()));
            if (overflow) for (int slot = 9; slot < 26; slot++) player.getInventory().setItem(slot, named("Overflow", 64));
            else {
                post.setAdminMode(false);
                player.getInventory().setItem(9, named("Alpha", 2)); player.getInventory().setItem(10, named("Beta", 3));
            }
        }
        if (mode.startsWith("wallet_")) {
            player.getInventory().setItem(9, ItemStack.EMPTY); player.getInventory().setItem(10, ItemStack.EMPTY);
            var wallet = player.getInventory().getItem(0);
            if (mode.equals("wallet_capacity")) {
                wallet.set(DataComponentRegistry.WALLET_CURRENCY.get(), 2500L);
                com.ashley.ceconomy.config.CEconomyConfig.COMMON.walletCurrencyCapacity.set(1000L);
                player.getInventory().setItem(9, new ItemStack(ItemRegistry.COPPER_COIN.get(), 10));
            } else {
                post.setAdminMode(false); post.setTradeStack(new ItemStack(ItemRegistry.WALLET.get()));
                if (mode.equals("wallet_spare")) player.getInventory().setItem(9, new ItemStack(ItemRegistry.WALLET.get()));
                if (mode.equals("wallet_purchase")) {
                    post.setBuyMode(false); post.setItem(0, new ItemStack(ItemRegistry.WALLET.get()));
                    post.setItem(1, new ItemStack(ItemRegistry.WALLET.get()));
                    wallet.set(DataComponentRegistry.WALLET_CURRENCY.get(), 500L);
                    player.getInventory().setItem(0, ItemStack.EMPTY); player.getInventory().setItem(10, wallet);
                }
            }
        }
        post.setChanged(); post.sync(); player.inventoryMenu.broadcastChanges();
        if (mode.equals("finder")) {
            Item[] items = {Items.DIAMOND, Items.EMERALD, Items.GOLD_INGOT, Items.IRON_INGOT, Items.NETHERITE_INGOT,
                    Items.WHEAT, Items.BREAD, Items.CARROT, Items.POTATO, Items.APPLE, Items.COAL, Items.REDSTONE};
            for (int i = 0; i < 19; i++) {
                var pos = origin.offset(3 + i % 15, 0, 4 + i / 15);
                level.setBlockAndUpdate(pos, BlockRegistry.TRADING_POST.get().defaultBlockState());
                var listing = (TradingPostBlockEntity) level.getBlockEntity(pos);
                listing.setTradeStack(new ItemStack(items[Math.max(0, i - 7)])); listing.setTradePrice(100 + i);
                listing.setTradeAmount(1 + i); listing.setAdminMode(i % 2 == 0); listing.setBuyMode(i % 3 == 0);
                listing.setItem(0, new ItemStack(listing.getTradeStack().getItem(), 32)); listing.sync();
            }
        }
        level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(origin).inflate(32)).forEach(net.minecraft.world.entity.Entity::discard);
        pending.removeIf(p -> p.player == player);
        pending.add(new Pending(player, player.server.overworld().getGameTime() + 20, () -> {
            if (mode.equals("finder")) player.server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), "trades");
            else if (mode.equals("wallet_capacity")) {
                player.getInventory().getItem(0).getItem().use(level, player, InteractionHand.MAIN_HAND);
            } else player.openMenu(new MenuProvider() {
                @Override public Component getDisplayName() { return Component.literal("GUI test: " + mode); }
                @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player owner) {
                    return new BulkTradeScreenHandler(id, inventory, post, true);
                }
            }, buf -> { buf.writeBlockPos(origin); buf.writeBoolean(true); });
            System.out.println("GUI_FIXTURE_READY " + mode);
        }));
    }
    @SubscribeEvent public static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        if (enabled() && originalWalletCapacity != null) {
            com.ashley.ceconomy.config.CEconomyConfig.COMMON.walletCurrencyCapacity.set(originalWalletCapacity);
            originalWalletCapacity = null;
        }
    }
    private static ItemStack named(String name, int count) {
        var stack = new ItemStack(Items.PAPER, count); stack.set(DataComponents.CUSTOM_NAME, Component.literal(name)); return stack;
    }
    @EventBusSubscriber(modid="ceconomy", value=net.neoforged.api.distmarker.Dist.CLIENT)
    public static final class Controls {
        private static int mode;
        @SubscribeEvent public static void key(net.neoforged.neoforge.client.event.InputEvent.Key event) {
            if (!enabled() || event.getAction() != org.lwjgl.glfw.GLFW.GLFW_PRESS) return;
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.player == null) return;
            if (event.getKey() == org.lwjgl.glfw.GLFW.GLFW_KEY_F7) {
                String[] modes = {"dynamic", "matching", "overflow", "sets", "finder", "wallet_capacity", "wallet_sale", "wallet_spare", "wallet_purchase"};
                mc.player.connection.sendCommand("cegui " + modes[++mode % modes.length]);
            } else if (event.getKey() == org.lwjgl.glfw.GLFW.GLFW_KEY_F8) {
                mc.options.guiScale().set(mc.options.guiScale().get() % 4 + 1); mc.resizeDisplay();
            } else if (event.getKey() == org.lwjgl.glfw.GLFW.GLFW_KEY_F9) {
                mc.player.connection.sendCommand("cegui audit");
                if (mc.screen instanceof com.ashley.ceconomy.screen.TradeFindScreen finder) {
                    try {
                        var field = finder.getClass().getDeclaredField("state"); field.setAccessible(true);
                        var snapshot = (com.ashley.ceconomy.packet.TradeFindSnapshot) field.get(finder);
                        System.out.println("GUI_FINDER_AUDIT page=" + snapshot.page() + " group=" + snapshot.locationGroup()
                                + " locationPage=" + snapshot.locationPage() + " totals=" + snapshot.locationTotals()
                                + " entries=" + snapshot.entries().stream().map(e -> e.pos().toShortString()).toList());
                    } catch (ReflectiveOperationException error) { throw new RuntimeException(error); }
                }
                net.minecraft.client.Screenshot.grab(mc.gameDirectory, mc.getMainRenderTarget(), message -> {});
            } else if (event.getKey() == org.lwjgl.glfw.GLFW.GLFW_KEY_F6 && mc.screen != null) {
                // Exercise the real screen gesture while the physical key chord holds Shift/Ctrl.
                double x = mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth();
                double y = mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / mc.getWindow().getScreenHeight();
                mc.screen.mouseClicked(x, y, 0); mc.screen.mouseReleased(x, y, 0);
            }
        }
    }
}
