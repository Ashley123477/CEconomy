package com.ashley.ceconomy.event;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.Event;

/** Fired on the server after a trading-post transaction completes successfully. */
public abstract class ItemTradeEvent extends Event {

    private final Player player;
    private final ItemStack stack;
    private final int amount;

    protected ItemTradeEvent(Player player, ItemStack stack, int amount) {
        this.player = player;
        this.stack = stack.copyWithCount(1);
        this.amount = amount;
    }

    public Player getPlayer() {
        return player;
    }

    public ItemStack getStack() {
        return stack;
    }

    public int getAmount() {
        return amount;
    }

    public static final class Sell extends ItemTradeEvent {
        public Sell(Player player, ItemStack stack, int amount) {
            super(player, stack, amount);
        }
    }

    public static final class Buy extends ItemTradeEvent {
        public Buy(Player player, ItemStack stack, int amount) {
            super(player, stack, amount);
        }
    }
}
