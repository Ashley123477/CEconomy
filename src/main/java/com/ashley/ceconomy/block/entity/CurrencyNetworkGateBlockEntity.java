package com.ashley.ceconomy.block.entity;

import com.ashley.ceconomy.api.location.Location;
import com.ashley.ceconomy.block.CurrencyNetworkGateBlock;
import com.ashley.ceconomy.block.entity.base.CurrencyNetworkBlockEntity;
import com.ashley.ceconomy.registry.BlockEntityTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public class CurrencyNetworkGateBlockEntity extends CurrencyNetworkBlockEntity {


    public CurrencyNetworkGateBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.CURRENCY_NETWORK_GATE.get(), pos, state);
    }

    public static void setConnectedState(Level level, BlockPos pos, boolean value) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof CurrencyNetworkGateBlock) {
            level.setBlock(pos, state.setValue(CurrencyNetworkGateBlock.CONNECTED, value), 3);
        }
    }


    public static void tick(Level level, BlockPos pos, BlockState state, CurrencyNetworkGateBlockEntity gate) {
        boolean connected = !level.hasNeighborSignal(pos);
        if (state.getValue(CurrencyNetworkGateBlock.CONNECTED) != connected) {
            setConnectedState(level, pos, connected);
        }
    }

    @Override
    public Direction[] getConnectedDirections() {
        if (level != null && level.getBlockState(worldPosition).getBlock() instanceof CurrencyNetworkGateBlock gate) {
            if (level.getBlockState(worldPosition).getValue(CurrencyNetworkGateBlock.CONNECTED)) {
                return Direction.values();
            }
        }
        return new Direction[]{};
    }

    public Location getLocation() {
        return new Location(level, worldPosition);
    }
}
