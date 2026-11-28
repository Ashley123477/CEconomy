package com.ashley.ceconomy.block;

import com.ashley.ceconomy.api.currency.inventory.EnderCurrencyInventory;
import com.ashley.ceconomy.block.entity.EnderBankBlockEntity;
import com.ashley.ceconomy.packet.EnderBankSyncPacket;
import com.ashley.ceconomy.screen.handler.EnderBankScreenHandler;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;

public class EnderBankBlock extends BaseEntityBlock {

    public EnderBankBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends EnderBankBlock> codec() {
        return simpleCodec(EnderBankBlock::new);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof EnderBankBlockEntity enderBankBlockEntity && player instanceof ServerPlayer serverPlayer) {
                EnderCurrencyInventory inventory = enderBankBlockEntity.getCurrencyInventory(player);

                serverPlayer.openMenu(new MenuProvider() {
                    @Override
                    public Component getDisplayName() {
                        return state.getBlock().getName();
                    }

                    @Nullable
                    @Override
                    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
                        return new EnderBankScreenHandler(id, playerInventory, enderBankBlockEntity);
                    }
                }, buf -> buf.writeBlockPos(pos));  // This replicates the buf functionality from NetworkHooks

                // Send the authoritative player-owned balance after the menu-open packet.
                EnderBankSyncPacket.sendToClient(serverPlayer, inventory.getCurrency());
            }
        }
        return InteractionResult.SUCCESS;
    }



    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EnderBankBlockEntity(pos, state);
    }
}
