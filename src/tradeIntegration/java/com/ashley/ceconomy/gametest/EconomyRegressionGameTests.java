package com.ashley.ceconomy.gametest;

import com.ashley.ceconomy.api.general.TradeHelper;
import com.ashley.ceconomy.api.helper.InventoryHelper;
import com.ashley.ceconomy.api.security.*;
import com.ashley.ceconomy.block.entity.BankBlockEntity;
import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.ceconomy.registry.BlockRegistry;
import com.ashley.ceconomy.registry.ItemRegistry;
import com.ashley.ceconomy.registry.DataComponentRegistry;
import com.ashley.ceconomy.screen.handler.BankScreenHandler;
import com.ashley.ceconomy.screen.handler.BulkTradeScreenHandler;
import com.ashley.ceconomy.screen.handler.EditTradeScreenHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiFunction;

/** Test-only class: not included in the release JAR. */
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = "ceconomy", bus = EventBusSubscriber.Bus.MOD)
public final class EconomyRegressionGameTests {
    private static final Map<BlockPos, BiFunction<Player, SecurityAction, SecurityDecision>> RULES = new HashMap<>();
    private static boolean registered;

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        if (!Boolean.getBoolean("ceconomy.tradeTests")) return;
        for (var method : EconomyRegressionGameTests.class.getDeclaredMethods())
            if (method.isAnnotationPresent(GameTest.class)) event.register(method);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("ceconomy", path);
    }

    private static void rule(BlockPos pos, BiFunction<Player, SecurityAction, SecurityDecision> rule) {
        if (!registered) {
            ExternalSecurityRegistry.register(id("regression_regions"), new ExternalSecurityProvider() {
                @Override public SecurityDecision checkAccess(Player player, Level level, BlockPos target,
                        ISecuredBlock secured, SecurityAction action) {
                    var check = RULES.get(target);
                    return check == null ? SecurityDecision.PASS : check.apply(player, action);
                }
            });
            registered = true;
        }
        RULES.put(pos, rule);
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
    public static void datapackResourcesLoad(GameTestHelper helper) {
        var level = helper.getLevel();
        for (String name : List.of("bank", "check", "wallet", "trading_post", "ender_bank",
                "currency_network_cable", "currency_network_gate", "currency_network_cable_block",
                "currency_network_cable_from_block", "raritanium_from_blasting_deepslate_raritanium_ore",
                "raritanium_from_blasting_raritanium_ore", "raritanium_from_smelting_deepslate_raritanium_ore",
                "raritanium_from_smelting_raritanium_ore")) {
            helper.assertTrue(level.getRecipeManager().byKey(id(name)).isPresent(), "Missing recipe: " + name);
            helper.assertTrue(level.getRecipeManager().byKey(id(name)).orElseThrow().value().getIngredients()
                    .stream().filter(ingredient -> !ingredient.isEmpty()).allMatch(ingredient -> !ingredient.hasNoItems()),
                    "Empty ingredient: " + name);
            helper.assertTrue(level.getServer().getAdvancements().get(id("recipes/misc/" + name)) != null,
                    "Missing advancement: " + name);
        }
        helper.assertTrue(level.getRecipeManager().byKey(id("bank")).orElseThrow().value()
                .getResultItem(level.registryAccess()).is(BlockRegistry.BANK_ITEM.get()), "Wrong bank result item");
        helper.assertTrue(BlockRegistry.RARITANIUM_ORE.get().defaultBlockState().is(BlockTags.MINEABLE_WITH_PICKAXE),
                "Mining tag not loaded");
        helper.assertTrue(BlockRegistry.RARITANIUM_ORE.get().defaultBlockState().is(BlockTags.NEEDS_IRON_TOOL),
                "Iron tool tag not loaded");
        helper.assertTrue(new ItemStack(ItemRegistry.WALLET.get()).is(net.minecraft.tags.TagKey.create(
                Registries.ITEM, ResourceLocation.fromNamespaceAndPath("curios", "wallet"))), "Wallet item tag not loaded");
        helper.assertTrue(level.registryAccess().registryOrThrow(NeoForgeRegistries.Keys.BIOME_MODIFIERS)
                .get(id("add_raritanium_ore")) != null, "Raritanium biome modifier not loaded");
        helper.assertTrue(level.registryAccess().registryOrThrow(Registries.BIOME)
                .getHolderOrThrow(net.minecraft.world.level.biome.Biomes.PLAINS).value().getGenerationSettings()
                .features().stream().flatMap(set -> set.stream()).anyMatch(feature -> feature.is(
                        com.ashley.ceconomy.registry.PlacedFeatureRegistry.RARITANIUM_ORE_PLACED_KEY)),
                "Raritanium feature not applied to overworld biome");
        helper.succeed();
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
    public static void nativeLootUsesModernSilkTouchPredicate(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        ItemStack tool = new ItemStack(Items.DIAMOND_PICKAXE);
        var state = BlockRegistry.RARITANIUM_ORE.get().defaultBlockState();
        var plain = Block.getDrops(state, helper.getLevel(), pos, null, null, tool);
        helper.assertTrue(!plain.isEmpty() && plain.stream().allMatch(s -> s.is(ItemRegistry.RARITANIUM.get())),
                "Plain ore mining incorrectly uses the silk branch");
        tool.enchant(helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                .getHolderOrThrow(Enchantments.SILK_TOUCH), 1);
        var silk = Block.getDrops(state, helper.getLevel(), pos, null, null, tool);
        helper.assertTrue(silk.size() == 1 && silk.get(0).is(BlockRegistry.RARITANIUM_ORE.get().asItem()),
                "Silk touch does not drop the ore");
        helper.succeed();
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
    public static void bankBalanceAndRegionGuardActualBreak(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 1, 1);
        helper.setBlock(relative, BlockRegistry.BANK.get());
        BankBlockEntity bank = helper.getBlockEntity(relative);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        bank.setSecurityOwner(player.getUUID(), "owner");
        bank.getCurrencyInventory().setCurrency(50);
        var denied = NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(helper.getLevel(), bank.getBlockPos(),
                bank.getBlockState(), player));
        helper.assertTrue(denied.isCanceled(), "Funded bank break allowed");
        helper.assertValueEqual(bank.getCurrencyInventory().getCurrency(), 50L, "Canceled break changed funds");
        bank.getCurrencyInventory().setCurrency(0);
        var allowed = NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(helper.getLevel(), bank.getBlockPos(),
                bank.getBlockState(), player));
        helper.assertFalse(allowed.isCanceled(), "Empty owner bank break denied");
        var drops = Block.getDrops(bank.getBlockState(), helper.getLevel(), bank.getBlockPos(), bank);
        helper.assertTrue(drops.size() == 1 && drops.get(0).is(BlockRegistry.BANK_ITEM.get())
                && drops.get(0).getCount() == 1, "Bank loot table missing or duplicate");
        rule(bank.getBlockPos(), (p, action) -> SecurityDecision.DENY);
        try {
            var regionDenied = NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(helper.getLevel(), bank.getBlockPos(),
                    bank.getBlockState(), player));
            helper.assertTrue(regionDenied.isCanceled(), "Empty bank bypassed region denial");
            helper.assertFalse(SecurityHelper.canAccess(helper.makeMockPlayer(GameType.CREATIVE), bank, SecurityAction.BREAK),
                    "Creative bypassed external region denial");
        } finally { RULES.remove(bank.getBlockPos()); }
        helper.succeed();
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
    public static void explosionsPreserveBankAndPost(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 1), BlockRegistry.BANK.get());
        helper.setBlock(new BlockPos(2, 1, 1), BlockRegistry.TRADING_POST.get());
        BankBlockEntity bank = helper.getBlockEntity(new BlockPos(1, 1, 1));
        TradingPostBlockEntity post = helper.getBlockEntity(new BlockPos(2, 1, 1));
        bank.getCurrencyInventory().setCurrency(1234);
        post.setItem(0, new ItemStack(Items.DIAMOND, 17));
        var explosion = new Explosion(helper.getLevel(), null, bank.getBlockPos().getX(), bank.getBlockPos().getY(),
                bank.getBlockPos().getZ(), 4, false, Explosion.BlockInteraction.DESTROY,
                List.of(bank.getBlockPos(), post.getBlockPos()));
        // Force both into the explosion list even though their resistance normally excludes them.
        explosion.finalizeExplosion(false);
        helper.assertTrue(helper.getLevel().getBlockEntity(bank.getBlockPos()) == bank, "Explosion removed bank");
        helper.assertTrue(helper.getLevel().getBlockEntity(post.getBlockPos()) == post, "Explosion removed post");
        helper.assertValueEqual(bank.getCurrencyInventory().getCurrency(), 1234L, "Explosion lost balance");
        helper.assertValueEqual(post.getItem(0).getCount(), 17, "Explosion released stock");
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                new net.minecraft.world.phys.AABB(bank.getBlockPos()).inflate(2)).isEmpty(),
                "Explosion spawned drops");
        helper.succeed();
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
    public static void postStockDropsOnceOnRemoval(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 1, 1);
        helper.setBlock(relative, BlockRegistry.TRADING_POST.get());
        TradingPostBlockEntity post = helper.getBlockEntity(relative);
        var state = post.getBlockState();
        ItemStack named = new ItemStack(Items.DIAMOND, 17);
        named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("stock"));
        post.setItem(0, named.copy());
        post.setItem(26, new ItemStack(Items.EMERALD, 9));
        // Same-block update must not emit inventory.
        state.onRemove(helper.getLevel(), post.getBlockPos(), state, false);
        helper.assertValueEqual(post.getItem(0).getCount(), 17, "Same-block update emptied inventory");
        helper.getLevel().destroyBlock(post.getBlockPos(), true);
        // Duplicate stale callback must not spawn more stock.
        state.onRemove(helper.getLevel(), post.getBlockPos(), Blocks.AIR.defaultBlockState(), false);
        helper.assertTrue(post.isEmpty(), "Removed inventory still holds stock");
        helper.runAfterDelay(1, () -> {
        var items = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                new net.minecraft.world.phys.AABB(post.getBlockPos()).inflate(1));
        helper.assertValueEqual(items.stream().filter(e -> ItemStack.isSameItemSameComponents(e.getItem(), named))
                .mapToInt(e -> e.getItem().getCount()).sum(), 17, "Stock lost, duplicated or components changed");
        helper.assertValueEqual(items.stream().filter(e -> e.getItem().is(Items.EMERALD))
                .mapToInt(e -> e.getItem().getCount()).sum(), 9, "Last inventory slot lost/duplicated");
        helper.assertValueEqual(items.stream().filter(e -> e.getItem().is(BlockRegistry.TRADING_POST.get().asItem()))
                .mapToInt(e -> e.getItem().getCount()).sum(), 1, "Block drop duplicated or missing");
        helper.succeed();
        });
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
    public static void purchaseOnlyUsesMainInventoryAndFailureIsAtomic(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 1), BlockRegistry.TRADING_POST.get());
        helper.setBlock(new BlockPos(2, 1, 1), BlockRegistry.BANK.get());
        TradingPostBlockEntity post = helper.getBlockEntity(new BlockPos(1, 1, 1));
        BankBlockEntity bank = helper.getBlockEntity(new BlockPos(2, 1, 1));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(post.getBlockPos().getCenter());
        post.setSecurityOwner(player.getUUID(), "owner"); bank.setSecurityOwner(player.getUUID(), "owner");
        post.setTradeStack(new ItemStack(Items.DIAMOND)); post.setTradeAmount(2); post.setTradePrice(20);
        post.setItem(0, new ItemStack(Items.DIAMOND, 5));
        ItemStack wallet = new ItemStack(ItemRegistry.WALLET.get());
        wallet.set(DataComponentRegistry.WALLET_CURRENCY.get(), 100L);
        player.getInventory().setItem(0, wallet);
        for (int slot = 1; slot < 36; slot++) player.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
        player.getInventory().setItem(35, new ItemStack(Items.DIAMOND, 63));
        helper.assertFalse(InventoryHelper.canInsertItem(player.getInventory(), new ItemStack(Items.DIAMOND), 2),
                "Capacity includes armor/offhand");
        TradeHelper.handleTrade(post, 20, 2, helper.getLevel(), player);
        helper.assertValueEqual(wallet.getOrDefault(DataComponentRegistry.WALLET_CURRENCY.get(), 0L), 100L,
                "Failed purchase deducted wallet funds");
        helper.assertValueEqual(post.getItem(0).getCount(), 5, "Failed purchase deducted stock");
        helper.assertValueEqual(bank.getCurrencyInventory().getCurrency(), 0L, "Failed purchase credited bank");
        player.getInventory().setItem(34, ItemStack.EMPTY);
        TradeHelper.handleTrade(post, 20, 2, helper.getLevel(), player);
        helper.assertValueEqual(wallet.getOrDefault(DataComponentRegistry.WALLET_CURRENCY.get(), 0L), 80L,
                "Successful purchase charged wrong amount");
        helper.assertValueEqual(post.getItem(0).getCount(), 3, "Successful purchase deducted wrong stock");
        helper.assertValueEqual(bank.getCurrencyInventory().getCurrency(), 20L, "Bank payment missing");
        helper.assertValueEqual(InventoryHelper.countItems(player.getInventory(), new ItemStack(Items.DIAMOND)), 65,
                "Purchased items missing");
        for (int slot = 36; slot < 41; slot++) helper.assertTrue(player.getInventory().getItem(slot).isEmpty(),
                "Purchase inserted into equipment slot " + slot);
        helper.succeed();
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
    public static void externalRolesAndUnownedRegionProtection(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 1), BlockRegistry.TRADING_POST.get());
        helper.setBlock(new BlockPos(2, 1, 1), BlockRegistry.BANK.get());
        TradingPostBlockEntity post = helper.getBlockEntity(new BlockPos(1, 1, 1));
        BankBlockEntity bank = helper.getBlockEntity(new BlockPos(2, 1, 1));
        Player member = helper.makeMockPlayer(GameType.SURVIVAL);
        member.setPos(post.getBlockPos().getX() + .5, post.getBlockPos().getY(), post.getBlockPos().getZ() + .5);
        Player officer = helper.makeMockPlayer(GameType.SURVIVAL);
        Player ally = helper.makeMockPlayer(GameType.SURVIVAL);
        for (ISecuredBlock secured : List.of(post, bank)) {
            secured.setSecurityOwner(null, "");
            for (SecurityAction action : List.of(SecurityAction.USE, SecurityAction.CONFIGURE, SecurityAction.BREAK))
                helper.assertTrue(SecurityHelper.canAccess(member, secured, action), "Unowned block is locked");
            secured.setSecurityOwner(UUID.randomUUID(), "old owner");
        }
        BiFunction<Player, SecurityAction, SecurityDecision> roles = (p, action) ->
                p == officer || (p == member && action == SecurityAction.USE) ? SecurityDecision.ALLOW : SecurityDecision.DENY;
        rule(post.getBlockPos(), roles); rule(bank.getBlockPos(), roles);
        try {
            for (ISecuredBlock secured : List.of(post, bank)) {
                helper.assertTrue(SecurityHelper.canAccess(member, secured, SecurityAction.USE), "Tenant member cannot use");
                for (SecurityAction action : List.of(SecurityAction.CONFIGURE, SecurityAction.BREAK)) {
                    helper.assertFalse(SecurityHelper.canAccess(member, secured, action), "Member gained officer rights");
                    helper.assertTrue(SecurityHelper.canAccess(officer, secured, action), "Officer cannot administer");
                }
                for (SecurityAction action : List.of(SecurityAction.USE, SecurityAction.CONFIGURE, SecurityAction.BREAK))
                    helper.assertFalse(SecurityHelper.canAccess(ally, secured, action), "Ally gained access");
            }
            var bulk = new BulkTradeScreenHandler(1, member.getInventory(), post, false);
            var edit = new EditTradeScreenHandler(2, member.getInventory(), post);
            var bankMenu = new BankScreenHandler(3, member.getInventory(), bank);
            helper.assertTrue(bulk.stillValid(member), "Member bulk menu denied");
            helper.assertFalse(edit.stillValid(member), "Member editor allowed");
            helper.assertTrue(bankMenu.stillValid(member), "Member bank menu denied");
            rule(bank.getBlockPos(), (p, a) -> SecurityDecision.DENY);
            helper.assertFalse(bankMenu.stillValid(member), "Revoked bank menu remained valid");
            post.setSecurityOwner(null, "");
            rule(post.getBlockPos(), (p, a) -> SecurityDecision.DENY);
            helper.assertFalse(SecurityHelper.canAccess(member, post, SecurityAction.USE), "Unowned post bypassed region");
            helper.assertFalse(bulk.stillValid(member), "Revoked bulk menu remained valid");
            post.setTradeStack(new ItemStack(Items.DIAMOND)); post.setTradePrice(20); post.setTradeAmount(1);
            post.setAdminMode(true);
            ItemStack wallet = new ItemStack(ItemRegistry.WALLET.get());
            wallet.set(DataComponentRegistry.WALLET_CURRENCY.get(), 100L);
            member.getInventory().setItem(0, wallet);
            TradeHelper.handleTrade(post, 20, 1, helper.getLevel(), member);
            helper.assertValueEqual(wallet.getOrDefault(DataComponentRegistry.WALLET_CURRENCY.get(), 0L), 100L,
                    "Ordinary trade bypassed region denial");
            helper.assertValueEqual(InventoryHelper.countItems(member.getInventory(), new ItemStack(Items.DIAMOND)), 0,
                    "Denied ordinary trade delivered an item");
            rule(post.getBlockPos(), (p, a) -> { throw new IllegalStateException("Test provider failure"); });
            helper.assertFalse(SecurityHelper.canAccess(member, post, SecurityAction.USE), "Failed provider unlocked post");
        } finally { RULES.remove(post.getBlockPos()); RULES.remove(bank.getBlockPos()); }
        helper.succeed();
    }
}
