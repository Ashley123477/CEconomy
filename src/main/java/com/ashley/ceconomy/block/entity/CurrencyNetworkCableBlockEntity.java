package com.ashley.ceconomy.block.entity;

import com.ashley.ceconomy.block.entity.base.CurrencyNetworkBlockEntity;
import com.ashley.ceconomy.registry.BlockEntityTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public class CurrencyNetworkCableBlockEntity extends CurrencyNetworkBlockEntity {

    public CurrencyNetworkCableBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.CURRENCY_NETWORK_CABLE.get(), pos, state);
    }
}
