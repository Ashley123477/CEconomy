package com.ashley.ceconomy.screen.handler;

import com.ashley.ceconomy.api.screen.handler.BaseScreenHandler;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.registry.ScreenHandlerTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.FriendlyByteBuf;

public class CheckScreenHandler extends BaseScreenHandler {

    private final boolean isMainHand;
    private final ItemStack checkStack;

    // Constructor for the server
    public CheckScreenHandler(int syncId, Inventory playerInventory, boolean isMainHand, ItemStack checkStack) {
        super(ScreenHandlerTypeRegistry.CHECK.get(), syncId);
        CEconomyMain.LOGGER.debug("Client: Creating CheckScreenHandler");
        this.isMainHand = isMainHand;
        this.checkStack = checkStack;
        addPlayerInventory(playerInventory, 69);
    }

    public CheckScreenHandler(int syncId, Inventory playerInventory, FriendlyByteBuf buf) {
        this(syncId, playerInventory,
                buf.readBoolean(),
                ItemStack.STREAM_CODEC.decode(new RegistryFriendlyByteBuf(buf, playerInventory.player.level().registryAccess()))
        );
    }

    @Override
    public boolean stillValid(Player player) {
        // The check must still be in the captured hand, otherwise the menu auto-closes.
        // Value-based check (static ItemStack.isSameItem compares item type only) because
        // the client decodes the menu's check stack from the open-screen packet into a
        // distinct instance, so object identity can never hold there; the server-side
        // CheckWritePacket keeps the strict object-identity check for write authority.
        return checkStack != null && !checkStack.isEmpty()
                && ItemStack.isSameItem(player.getItemInHand(isMainHand ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND), checkStack);
    }

    @Override
    public int getContainerSize() {
        return 0;
    }

    public boolean isMainHand() {
        return isMainHand;
    }

    public ItemStack getCheckStack() {
        return checkStack;
    }
}
