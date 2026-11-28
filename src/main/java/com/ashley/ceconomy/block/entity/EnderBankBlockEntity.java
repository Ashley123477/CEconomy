package com.ashley.ceconomy.block.entity;

import com.ashley.ceconomy.api.currency.inventory.EnderCurrencyInventory;
import com.ashley.ceconomy.registry.BlockEntityTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class EnderBankBlockEntity extends BlockEntity {

    public EnderBankBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.ENDER_BANK.get(), pos, state);
    }

    public EnderCurrencyInventory getCurrencyInventory(Player player) {
        // Ender Bank currency belongs to the player, never to an individual block.
        return new EnderCurrencyInventory(player);
    }
}
