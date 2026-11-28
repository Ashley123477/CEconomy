package com.ashley.ceconomy.gametest;

import com.ashley.ceconomy.api.currency.inventory.BlockCurrencyInventory;
import com.ashley.ceconomy.api.currency.inventory.EnderCurrencyInventory;
import com.ashley.ceconomy.api.currency.network.CurrencyNetworkHelper;
import com.ashley.ceconomy.api.general.TradeHelper;
import com.ashley.ceconomy.api.helper.InventoryHelper;
import com.ashley.ceconomy.block.entity.BankBlockEntity;
import com.ashley.ceconomy.block.entity.CurrencyNetworkCableBlockEntity;
import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.ceconomy.main.CEconomyRef;
import com.ashley.ceconomy.registry.BlockRegistry;
import com.ashley.ceconomy.registry.DataComponentRegistry;
import com.ashley.ceconomy.registry.ItemRegistry;
import com.ashley.ceconomy.screen.handler.CheckScreenHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.SimpleContainer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(CEconomyRef.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CEconomyGameTests {

    private CEconomyGameTests() {
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
    public static void tradeFindVisibilityPersistsAndDefaultsToListed(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var state = BlockRegistry.TRADING_POST.get().defaultBlockState();
        var original = new TradingPostBlockEntity(BlockPos.ZERO, state);
        original.setTradeStack(new ItemStack(Items.DIAMOND));
        original.setHiddenFromFind(true);
        CompoundTag saved = original.saveWithoutMetadata(registries);
        var restored = new TradingPostBlockEntity(BlockPos.ZERO, state);
        restored.loadWithComponents(saved, registries);
        helper.assertTrue(restored.isHiddenFromFind(), "Hidden preference was lost on restart");
        helper.assertTrue(restored.isTradeValid(), "Hiding disabled the trade");
        helper.assertTrue(original.getUpdateTag(registries).getBoolean("HiddenFromFind"), "Visibility missing from client sync");
        saved.remove("HiddenFromFind");
        restored.loadWithComponents(saved, registries);
        helper.assertFalse(restored.isHiddenFromFind(), "Legacy posts should be listed by default");
        helper.succeed();
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
    public static void tradeDirectoryFiltersHidesAndRemovesPosts(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, BlockRegistry.TRADING_POST.get());
        TradingPostBlockEntity post = helper.getBlockEntity(pos);
        post.setTradeStack(new ItemStack(Items.DIAMOND));
        post.setTradePrice(120);
        var directory = com.ashley.ceconomy.trades.TradeDirectory.get(helper.getLevel().getServer());
        var server = helper.getLevel().getServer();
        var absolute = helper.absolutePos(pos);
        helper.assertTrue(directory.search(server, "minecraft:diamond", 1).stream().anyMatch(e -> e.pos().equals(absolute)), "Selling post missing");
        post.setBuyMode(true);
        helper.assertFalse(directory.search(server, "diamond", 1).stream().anyMatch(e -> e.pos().equals(absolute)), "Buy post shown under selling");
        helper.assertTrue(directory.search(server, "diamond", 2).stream().anyMatch(e -> e.pos().equals(absolute)), "Buying post missing");
        post.setHiddenFromFind(true);
        helper.assertFalse(directory.search(server, "", 0).stream().anyMatch(e -> e.pos().equals(absolute)), "Hidden location leaked");
        post.setHiddenFromFind(false);
        helper.assertTrue(directory.search(server, "", 0).stream().anyMatch(e -> e.pos().equals(absolute)), "Relisting failed");
        helper.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR);
        helper.assertFalse(directory.search(server, "", 0).stream().anyMatch(e -> e.pos().equals(absolute)), "Broken post remained listed");
        helper.succeed();
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
    public static void currencyInventoryRejectsInvalidTransactions(GameTestHelper helper) {
        BlockCurrencyInventory inventory = new BlockCurrencyInventory(100);
        inventory.depositCurrency(80);
        inventory.depositCurrency(30);
        inventory.withdrawCurrency(-25);

        helper.assertValueEqual(inventory.getCurrency(), 80L,
                "Over-capacity and negative transactions must not change the balance");
        helper.assertFalse(inventory.canDepositCurrency(Long.MAX_VALUE),
                "An overflowing deposit must be rejected");
        helper.assertFalse(inventory.canWithdrawCurrency(-1),
                "A negative withdrawal must be rejected");
        helper.succeed();
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
    public static void bankInventoryPersists(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        BankBlockEntity original = new BankBlockEntity(pos, BlockRegistry.BANK.get().defaultBlockState());
        original.getCurrencyInventory().setCurrency(12_345L);
        original.inventory.setStackInSlot(BankBlockEntity.WALLET_SLOT, new ItemStack(ItemRegistry.WALLET.get()));

        CompoundTag saved = original.saveWithoutMetadata(registries);
        BankBlockEntity restored = new BankBlockEntity(pos, BlockRegistry.BANK.get().defaultBlockState());
        restored.loadWithComponents(saved, registries);

        helper.assertValueEqual(restored.getCurrencyInventory().getCurrency(), 12_345L,
                "Bank currency did not survive an NBT round trip");
        helper.assertTrue(restored.inventory.getStackInSlot(BankBlockEntity.WALLET_SLOT).is(ItemRegistry.WALLET.get()),
                "Bank wallet slot did not survive an NBT round trip");
        helper.succeed();
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
    public static void bankAutoDepositStopsWhenItemReplacedByWallet(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, BlockRegistry.BANK.get());
        BankBlockEntity bank = helper.getBlockEntity(pos);
        BlockState state = BlockRegistry.BANK.get().defaultBlockState();

        // Start a gradual deposit of gold coins (value 100 each).
        bank.inventory.setStackInSlot(BankBlockEntity.VALUABLE_ITEM_SLOT, new ItemStack(ItemRegistry.GOLD_COIN.get(), 5));
        for (int i = 0; i < 3; i++) {
            BankBlockEntity.tick(helper.getLevel(), pos, state, bank);
        }

        helper.assertValueEqual(bank.getCurrencyInventory().getCurrency(), 300L,
                "Gold coins were not deposited into the bank while processing");
        helper.assertValueEqual(bank.inventory.getStackInSlot(BankBlockEntity.VALUABLE_ITEM_SLOT).getCount(), 2,
                "The gold coin stack was not shrunk while being deposited");

        // Replace the remaining coins with a wallet mid-deposit.
        bank.inventory.setStackInSlot(BankBlockEntity.VALUABLE_ITEM_SLOT, new ItemStack(ItemRegistry.WALLET.get()));
        for (int i = 0; i < 3; i++) {
            BankBlockEntity.tick(helper.getLevel(), pos, state, bank);
        }

        ItemStack walletStack = bank.inventory.getStackInSlot(BankBlockEntity.VALUABLE_ITEM_SLOT);
        helper.assertTrue(walletStack.is(ItemRegistry.WALLET.get()),
                "The wallet placed in the valuable item slot was destroyed during an in-progress deposit");
        helper.assertValueEqual(walletStack.getCount(), 1,
                "The wallet placed in the valuable item slot was shrunk during an in-progress deposit");
        helper.assertValueEqual(bank.getCurrencyInventory().getCurrency(), 300L,
                "The bank kept depositing currency after the valuable item was replaced");
        helper.succeed();
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
    public static void tradingPostSettingsPersist(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        TradingPostBlockEntity original = new TradingPostBlockEntity(pos, BlockRegistry.TRADING_POST.get().defaultBlockState());
        original.setTradeStack(new ItemStack(Items.DIAMOND));
        original.setTradeAmount(7);
        original.setTradePrice(250L);
        original.setBuyMode(true);
        original.setAdminMode(true);

        CompoundTag saved = original.saveWithoutMetadata(registries);
        TradingPostBlockEntity restored = new TradingPostBlockEntity(pos, BlockRegistry.TRADING_POST.get().defaultBlockState());
        restored.loadWithComponents(saved, registries);

        helper.assertTrue(restored.getTradeStack().is(Items.DIAMOND), "Trading Post item did not persist");
        helper.assertValueEqual(restored.getTradeAmount(), 7, "Trading Post amount did not persist");
        helper.assertValueEqual(restored.getTradePrice(), 250L, "Trading Post price did not persist");
        helper.assertTrue(restored.isBuyMode(), "Trading Post mode did not persist");
        helper.assertTrue(restored.isAdminMode(), "Trading Post admin state did not persist");
        helper.succeed();
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
    public static void enderBankBalanceIsSharedForPlayer(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        EnderCurrencyInventory firstBank = new EnderCurrencyInventory(player);
        EnderCurrencyInventory secondBank = new EnderCurrencyInventory(player);

        firstBank.setCurrency(54_321L);
        helper.assertValueEqual(secondBank.getCurrency(), 54_321L,
                "A second Ender Bank view did not read the same player balance");
        secondBank.withdrawCurrency(321L);
        helper.assertValueEqual(firstBank.getCurrency(), 54_000L,
                "An Ender Bank update was not visible through the other view");
        helper.succeed();
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
    public static void tradingDoesNotMutateTemplateStack(GameTestHelper helper) {
        BlockPos relativePos = new BlockPos(1, 1, 1);
        helper.setBlock(relativePos, BlockRegistry.TRADING_POST.get());
        TradingPostBlockEntity tradingPost = helper.getBlockEntity(relativePos);
        tradingPost.setTradeStack(new ItemStack(Items.DIAMOND, 64));
        tradingPost.setTradeAmount(1);
        tradingPost.setTradePrice(0);
        tradingPost.setAdminMode(true);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().add(new ItemStack(ItemRegistry.WALLET.get()));
        player.setPos(tradingPost.getBlockPos().getCenter());
        TradeHelper.handleTrade(tradingPost, 0, 1, helper.getLevel(), player);

        helper.assertValueEqual(com.ashley.ceconomy.api.helper.InventoryHelper.countItems(player.getInventory(), Items.DIAMOND), 1,
                "Fixture did not complete the purchase");
        helper.assertValueEqual(tradingPost.getTradeStack().getCount(), 64,
                "Completing a trade mutated the stored display/template stack");
        helper.succeed();
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
    public static void currencyNetworkTraversesCablesToBank(GameTestHelper helper) {
        BlockPos tradingPostPos = new BlockPos(1, 1, 1);
        BlockPos cablePos = new BlockPos(2, 1, 1);
        BlockPos bankPos = new BlockPos(3, 1, 1);
        helper.setBlock(tradingPostPos, BlockRegistry.TRADING_POST.get());
        helper.setBlock(cablePos, BlockRegistry.CURRENCY_NETWORK_CABLE.get());
        helper.setBlock(bankPos, BlockRegistry.BANK.get());

        TradingPostBlockEntity tradingPost = helper.getBlockEntity(tradingPostPos);
        CurrencyNetworkCableBlockEntity cable = helper.getBlockEntity(cablePos);
        BankBlockEntity bank = helper.getBlockEntity(bankPos);
        UUID owner = UUID.randomUUID();
        tradingPost.setOwner(owner);
        cable.getSecurityProfile().setOwnerID(owner);
        bank.getSecurityProfile().setOwnerID(owner);
        bank.getCurrencyInventory().setCurrency(2_016L);

        helper.assertTrue(
                CurrencyNetworkHelper.getConnectedBankWithMostCurrency(tradingPost.getLocation()) == bank,
                "The network scan did not traverse a cable to the connected Bank"
        );
        helper.succeed();
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
    public static void externalOwnershipTransferUpdatesTradingPost(GameTestHelper helper) {
        BlockPos tradingPostPos = new BlockPos(1, 1, 1);
        helper.setBlock(tradingPostPos, BlockRegistry.TRADING_POST.get());
        TradingPostBlockEntity tradingPost = helper.getBlockEntity(tradingPostPos);
        Player newOwner = helper.makeMockPlayer(GameType.SURVIVAL);

        tradingPost.setSecurityOwner(newOwner.getUUID(), newOwner.getName().getString());

        helper.assertValueEqual(tradingPost.getSecurityProfile().getOwnerID(), newOwner.getUUID(),
                "The public ownership-transfer API did not update the SecurityProfile");
        helper.assertTrue(tradingPost.isOwner(newOwner),
                "The Trading Post's legacy owner field was not updated with its SecurityProfile");
        helper.succeed();
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
    public static void bankDepositPausesAtCapacityAndResumes(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, BlockRegistry.BANK.get());
        BankBlockEntity bank = helper.getBlockEntity(pos);
        BlockState state = BlockRegistry.BANK.get().defaultBlockState();

        // Gold coins are worth 100 each (data/ceconomy/valuable/valuable_items.json).
        long coinValue = 100L;
        long capacity = bank.getCurrencyInventory().getCurrencyCapacity();

        // Prefill the bank so that exactly two gold coins still fit.
        bank.getCurrencyInventory().depositCurrency(capacity - 2 * coinValue);
        bank.inventory.setStackInSlot(BankBlockEntity.VALUABLE_ITEM_SLOT, new ItemStack(ItemRegistry.GOLD_COIN.get(), 5));

        // Tick well past the point where the bank hits capacity: the deposit must pause exactly there.
        for (int i = 0; i < 5; i++) {
            BankBlockEntity.tick(helper.getLevel(), pos, state, bank);
        }

        helper.assertValueEqual(bank.getCurrencyInventory().getCurrency(), capacity,
                "The deposit continued after the bank reached its capacity");
        helper.assertValueEqual(bank.inventory.getStackInSlot(BankBlockEntity.VALUABLE_ITEM_SLOT).getCount(), 3,
                "More than two coins were deposited before the bank hit capacity");
        helper.assertValueEqual(bank.getRemainingDeposit(), 3,
                "The remaining deposit counter did not freeze at the paused value");

        // Free up space: the paused deposit must resume.
        bank.getCurrencyInventory().withdrawCurrency(2 * coinValue);
        BankBlockEntity.tick(helper.getLevel(), pos, state, bank);

        helper.assertValueEqual(bank.getCurrencyInventory().getCurrency(), capacity - coinValue,
                "The paused deposit did not resume after space was freed");
        helper.assertValueEqual(bank.inventory.getStackInSlot(BankBlockEntity.VALUABLE_ITEM_SLOT).getCount(), 2,
                "The resumed deposit did not consume the next coin");
        helper.assertValueEqual(bank.getRemainingDeposit(), 2,
                "The remaining deposit counter was not decremented on resume");
        helper.succeed();
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
    public static void bankDepositAbortsWhenValuableItemSlotCleared(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, BlockRegistry.BANK.get());
        BankBlockEntity bank = helper.getBlockEntity(pos);
        BlockState state = BlockRegistry.BANK.get().defaultBlockState();

        bank.inventory.setStackInSlot(BankBlockEntity.VALUABLE_ITEM_SLOT, new ItemStack(ItemRegistry.GOLD_COIN.get(), 5));
        // Tick until a couple of coins were consumed and a deposit is still in progress.
        BankBlockEntity.tick(helper.getLevel(), pos, state, bank);
        BankBlockEntity.tick(helper.getLevel(), pos, state, bank);

        helper.assertTrue(bank.getRemainingDeposit() > 0,
                "No in-progress deposit was left after two ticks");
        long balanceBefore = bank.getCurrencyInventory().getCurrency();

        // Clear the slot mid-deposit: the rest of the deposit must be aborted,
        // and no currency may be deposited for the missing items.
        bank.inventory.setStackInSlot(BankBlockEntity.VALUABLE_ITEM_SLOT, ItemStack.EMPTY);
        for (int i = 0; i < 3; i++) {
            BankBlockEntity.tick(helper.getLevel(), pos, state, bank);
        }

        helper.assertValueEqual(bank.getCurrencyInventory().getCurrency(), balanceBefore,
                "Ghost currency was deposited after the valuable item slot was cleared mid-deposit");
        helper.assertValueEqual(bank.getRemainingDeposit(), 0,
                "The remaining deposit counter was not zeroed after the slot was cleared");
        helper.succeed();
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
    public static void bankPlacementCurrencyRestoreRespectsGameMode(GameTestHelper helper) {
        BlockPos creativePos = new BlockPos(2, 1, 1);
        BlockPos survivalPos = new BlockPos(3, 1, 1);
        BlockState state = BlockRegistry.BANK.get().defaultBlockState();

        // A bank item carrying wallet currency, like one dropped from a survival break.
        ItemStack bankItem = new ItemStack(BlockRegistry.BANK_ITEM.get());
        bankItem.set(DataComponentRegistry.WALLET_CURRENCY.get(), 500L);

        helper.setBlock(creativePos, BlockRegistry.BANK.get());
        helper.setBlock(survivalPos, BlockRegistry.BANK.get());
        BankBlockEntity creativeBank = helper.getBlockEntity(creativePos);
        BankBlockEntity survivalBank = helper.getBlockEntity(survivalPos);

        // makePlayer() does not exist in 1.21.1; makeMockPlayer overrides isCreative()
        // to match the requested game mode, which is what setPlacedBy checks.
        Player creativePlacer = helper.makeMockPlayer(GameType.CREATIVE);
        BlockRegistry.BANK.get().setPlacedBy(helper.getLevel(), helper.absolutePos(creativePos), state, creativePlacer, bankItem);
        helper.assertValueEqual(creativeBank.getCurrencyInventory().getCurrency(), 0L,
                "A creative-mode placement restored the placed item's currency into a new bank");

        Player survivalPlacer = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockRegistry.BANK.get().setPlacedBy(helper.getLevel(), helper.absolutePos(survivalPos), state, survivalPlacer, bankItem);
        helper.assertValueEqual(survivalBank.getCurrencyInventory().getCurrency(), 500L,
                "A survival placement did not restore the placed item's currency into the new bank");
        helper.succeed();
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
    public static void checkMenuInvalidWhenCheckLeavesHand(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack checkStack = new ItemStack(ItemRegistry.CHECK.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, checkStack);

        CheckScreenHandler handler = new CheckScreenHandler(1, player.getInventory(), true, checkStack);
        player.containerMenu = handler;
        helper.assertTrue(handler.stillValid(player), "Check menu invalid while its check is held");
        helper.assertTrue(handler.isMainHand(),
                "The check menu did not track the hand it was opened from");
        helper.assertValueEqual(handler.getCheckStack(), checkStack,
                "The check menu did not capture the check stack it was opened with");

        // Test the menu's validity rule without a mock login's unnegotiated connection.
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND));
        helper.assertFalse(handler.stillValid(player), "Check menu remained valid after its check left the hand");
        player.closeContainer();

        helper.assertFalse(player.containerMenu instanceof CheckScreenHandler,
                "The check screen stayed open after the check left the player's hand");
        helper.succeed();
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
    public static void insertItemDoesNotMergeDifferentComponents(GameTestHelper helper) {
        DataComponentType<Long> currency = DataComponentRegistry.WALLET_CURRENCY.get();

        // Slot 0: 10 bank items carrying a 300 balance each.
        ItemStack inSlot = new ItemStack(BlockRegistry.BANK_ITEM.get(), 10);
        inSlot.set(currency, 300L);
        // Incoming: 1 bank item carrying a 500 balance.
        ItemStack toInsert = new ItemStack(BlockRegistry.BANK_ITEM.get(), 1);
        toInsert.set(currency, 500L);

        SimpleContainer container = new SimpleContainer(2);
        container.setItem(0, inSlot);

        InventoryHelper.insertItem(container, toInsert, 1);

        helper.assertValueEqual(container.getItem(0).getCount(), 10,
                "insertItem merged a component-mismatched stack into an existing stack");
        helper.assertValueEqual(container.getItem(0).getOrDefault(currency, 0L), 300L,
                "The existing stack's components were altered by the merge");
        helper.assertValueEqual(container.getItem(1).getCount(), 1,
                "The inserted component-bearing stack was not placed in its own slot");
        helper.assertValueEqual(container.getItem(1).getOrDefault(currency, 0L), 500L,
                "The inserted stack's component data was lost");
        helper.succeed();
    }
}
