package com.ashley.ceconomy.item;

import com.ashley.ceconomy.api.general.MathHelper;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.registry.ItemRegistry;
import com.ashley.ceconomy.registry.SoundEventRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.function.Supplier;

public class MoneyBagItem extends Item {

    private final Supplier<Integer> minAmountSupplier;
    private final Supplier<Integer> maxAmountSupplier;

    public MoneyBagItem(Supplier<Integer> minAmountSupplier, Supplier<Integer> maxAmountSupplier) {
        super(new Properties());
        this.minAmountSupplier = minAmountSupplier;
        this.maxAmountSupplier = maxAmountSupplier;
    }

    public int getMinAmount() {
        return minAmountSupplier.get();
    }

    public int getMaxAmount() {
        return maxAmountSupplier.get();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level world, Player player, InteractionHand hand) {

        ItemStack stack = player.getItemInHand(hand);

        if (!world.isClientSide) {
            stack.shrink(1); // Reduce the stack size by 1
            giveCoins(world, player);

            if (stack.getItem() == ItemRegistry.RICH_MONEY_BAG.get()) {
                world.playSound(null, player.getOnPos(), SoundEventRegistry.RICH_MONEY_BAG.get(), SoundSource.PLAYERS, 0.1F, 1.0F);
            } else {
                world.playSound(null, player.getOnPos(), SoundEventRegistry.CHEAP_MONEY_BAG.get(), SoundSource.PLAYERS, 0.1F, 1.0F);
            }
        }

        return InteractionResultHolder.success(stack);
    }

    private void giveCoins(Level world, Player player) {
        if (!world.isClientSide && player instanceof ServerPlayer) {
            int minAmount = getMinAmount();
            int maxAmount = getMaxAmount();

            CEconomyMain.LOGGER.info("Config values - Min Amount: " + minAmount + ", Max Amount: " + maxAmount);

            if (minAmount > maxAmount) {
                minAmount = maxAmount;
            }

            int totalAmount = minAmount + MathHelper.random.nextInt(maxAmount - minAmount + 1);

            CEconomyMain.LOGGER.info("Generated total amount: " + totalAmount);

            int remainingAmount = totalAmount;

            int netherite = remainingAmount / 100000;
            remainingAmount %= 100000;

            int diamond = remainingAmount / 10000;
            remainingAmount %= 10000;

            int platinum = remainingAmount / 1000;
            remainingAmount %= 1000;

            int gold = remainingAmount / 100;
            remainingAmount %= 100;

            int silver = remainingAmount / 10;
            remainingAmount %= 10;

            int copper = remainingAmount;

            CEconomyMain.LOGGER.info("Coin distribution - Netherite: " + netherite + ", Diamond: " + diamond +
                    ", Platinum: " + platinum + ", Gold: " + gold + ", Silver: " + silver + ", Copper: " + copper);

            distributeCoins(player, ItemRegistry.NETHERITE_COIN.get(), netherite);
            distributeCoins(player, ItemRegistry.DIAMOND_COIN.get(), diamond);
            distributeCoins(player, ItemRegistry.PLATINUM_COIN.get(), platinum);
            distributeCoins(player, ItemRegistry.GOLD_COIN.get(), gold);
            distributeCoins(player, ItemRegistry.SILVER_COIN.get(), silver);
            distributeCoins(player, ItemRegistry.COPPER_COIN.get(), copper);
        }
    }

    private void distributeCoins(Player player, Item coinItem, int count) {
        if (count <= 0) return;

        while (count > 0) {
            // Create a temporary ItemStack to get the max stack size
            ItemStack tempStack = new ItemStack(coinItem);
            int maxStackSize = tempStack.getMaxStackSize();  // Correct way to get max stack size

            int toGive = Math.min(count, maxStackSize);
            ItemStack stack = new ItemStack(coinItem, toGive);

            if (!player.getInventory().add(stack)) {
                player.drop(stack, false);
            }

            count -= toGive;
        }
    }
}
