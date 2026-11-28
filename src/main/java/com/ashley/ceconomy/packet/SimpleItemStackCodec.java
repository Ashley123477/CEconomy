package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.main.CEconomyMain;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

/**
 * Item identity/count codec for payloads registered against FriendlyByteBuf.
 * These packets only need the selected item and count; authoritative wallet
 * currency is transmitted separately.
 */
final class SimpleItemStackCodec {

    private SimpleItemStackCodec() {
    }

    static ItemStack read(FriendlyByteBuf buffer) {
        int itemId = buffer.readVarInt();
        if (itemId < 0 || itemId >= BuiltInRegistries.ITEM.size()) {
            CEconomyMain.LOGGER.warn("SimpleItemStackCodec: invalid item id " + itemId + ", replacing with empty stack");
            return ItemStack.EMPTY;
        }
        int count = buffer.readVarInt();
        return count <= 0 ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.byId(itemId), count);
    }

    static void write(FriendlyByteBuf buffer, ItemStack stack) {
        buffer.writeVarInt(BuiltInRegistries.ITEM.getId(stack.getItem()));
        buffer.writeVarInt(stack.getCount());
    }
}
