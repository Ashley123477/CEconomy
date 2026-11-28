package com.ashley.ceconomy.compat;

import com.ashley.ceconomy.item.WalletItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import top.theillusivec4.curios.api.CuriosCapability;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

public class CuriosCompat {

    public static ItemStack getWalletFromCurios(Player player) {
        @Nullable ICuriosItemHandler curiosHandler = player.getCapability(CuriosCapability.INVENTORY, null);
        if (curiosHandler != null) {
            for (var entry : curiosHandler.getCurios().entrySet()) {
                var stacksHandler = entry.getValue();
                for (int slot = 0; slot < stacksHandler.getSlots(); slot++) {
                    ItemStack stack = stacksHandler.getStacks().getStackInSlot(slot);
                    if (stack.getItem() instanceof WalletItem) {
                        return stack;
                    }
                }
            }
        }
        return ItemStack.EMPTY;
    }

    public static class WalletCurio implements ICurioItem {
        @Override
        public boolean canEquip(SlotContext slotContext, ItemStack stack) {
            return "wallet".equals(slotContext.identifier());
        }

        @Override
        public void curioTick(SlotContext slotContext, ItemStack stack) {
            // Handle logic for equipped wallet
        }

        @Override
        public boolean canUnequip(SlotContext slotContext, ItemStack stack) {
            return true;
        }
    }
}
