package com.ashley.ceconomy.item;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class CoinItem extends BlockItem {

    public CoinItem(Block block) {
        super(block, new Properties());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        ItemStack stack = context.getItemInHand();

        // A pile holds 8 coins: require 8 unless a creative player places it. Automated placers
        // (no player) must pay too, or one coin would become a pile worth eight.
        boolean creative = context.getPlayer() != null && context.getPlayer().isCreative();
        if (creative || stack.getCount() >= 8) {
            return place(new BlockPlaceContext(context));
        }

        return InteractionResult.FAIL;
    }

    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        // Decrement the stack by 7 after placing the block. Creative players keep
        // their full stack, since placement is allowed with any count for them.
        Player player = context.getPlayer();
        if (player == null || !player.isCreative()) {
            context.getItemInHand().shrink(7);
        }
        return super.placeBlock(context, state);
    }
}
