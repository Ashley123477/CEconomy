package com.ashley.ceconomy.item;

import com.ashley.ceconomy.api.currency.inventory.ICurrencyInventoryItem;
import com.ashley.ceconomy.api.currency.inventory.ItemCurrencyInventory;
import com.ashley.ceconomy.api.item.IPlaceInCurrencyContainer;
import com.ashley.ceconomy.config.CEconomyConfig;
import com.ashley.ceconomy.registry.DataComponentRegistry;
import com.ashley.ceconomy.screen.handler.CheckScreenHandler;
import net.minecraft.network.chat.Component;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class CheckItem extends Item implements ICurrencyInventoryItem, IPlaceInCurrencyContainer {

    public CheckItem() {
        super(new Properties().stacksTo(1));
    }

    public static boolean isWritten(ItemStack stack) {
        return stack.getOrDefault(DataComponentRegistry.WRITTEN_CHECK.get(), false);
    }
    public static void setWritten(ItemStack stack) {
        stack.set(DataComponentRegistry.WRITTEN_CHECK.get(), true);
    }
    @Override
    public Component getName(ItemStack stack) {
        return isWritten(stack) ? Component.translatable("item.ceconomy.written_check") : super.getName(stack);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (level.isClientSide()) {
            return InteractionResultHolder.pass(stack);
        }

        if (isWritten(stack)) {
            return InteractionResultHolder.pass(stack);
        }

        if (player instanceof ServerPlayer serverPlayer) {
            boolean inMainHand = hand == InteractionHand.MAIN_HAND;
            serverPlayer.openMenu(new net.minecraft.world.MenuProvider() {
                @Override
                public Component getDisplayName() {
                    return stack.getHoverName();
                }

                @Override
                public AbstractContainerMenu createMenu(int id, Inventory inventory, Player menuPlayer) {
                    return new CheckScreenHandler(id, inventory, inMainHand, stack);
                }
            }, buffer -> {
                buffer.writeBoolean(inMainHand);
                ItemStack.STREAM_CODEC.encode(
                        new RegistryFriendlyByteBuf(buffer, serverPlayer.registryAccess()),
                        stack
                );
            });
        }

        return InteractionResultHolder.success(stack);
    }





    @Override
    public ItemCurrencyInventory getCurrencyInventory(ItemStack stack) {
        return new ItemCurrencyInventory(CEconomyConfig.COMMON.checkCurrencyCapacity.get(), stack);
    }

    @Override
    public boolean showCapacityInTooltip(ItemStack stack) {
        return false;
    }

    @Override
    public boolean consumeInCurrencyContainer(ItemStack stack) {
        return isWritten(stack);
    }
}
