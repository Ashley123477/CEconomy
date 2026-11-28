package com.ashley.ceconomy.screen.handler;

import com.ashley.ceconomy.api.screen.handler.BaseScreenHandler;
import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.packet.TradingPostSetBuyModeS2CPacket;
import com.ashley.ceconomy.registry.ScreenHandlerTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.SlotItemHandler;

public class EditTradeScreenHandler extends BaseScreenHandler {

    private TradingPostBlockEntity tradingPost;

    public EditTradeScreenHandler(int syncId, Inventory playerInv, FriendlyByteBuf data) {
        this(syncId, playerInv, getBlockEntity(playerInv.player.level(), data.readBlockPos()));

        // Send the current buyMode state to the client
        if (tradingPost != null && playerInv.player instanceof ServerPlayer serverPlayer) {
            TradingPostSetBuyModeS2CPacket.sendToClient(serverPlayer, tradingPost.getBlockPos(), tradingPost.isBuyMode());
        }
    }

    public EditTradeScreenHandler(int syncId, Inventory playerInv, BlockEntity blockEntity) {
        super(ScreenHandlerTypeRegistry.EDIT_TRADE.get(), syncId);

        if (blockEntity instanceof TradingPostBlockEntity tradingPost) {
            this.tradingPost = tradingPost;
        } else {
            // On the client the block entity may be missing or of the wrong type when
            // the open-screen packet is processed; continue with a null trading post
            // so the menu can auto-close instead of throwing.
            CEconomyMain.LOGGER.warn("EditTradeScreenHandler: Block entity is not an instance of TradingPostBlockEntity ("
                    + (blockEntity == null ? "null" : blockEntity.getClass().getSimpleName())
                    + "); opening menu with a null trading post");
            this.tradingPost = null;
        }


        // Trading Post Inventory
        if (tradingPost != null) {
            for (int rowY = 0; rowY < 3; rowY++) {
                for (int rowX = 0; rowX < 9; rowX++) {
                    addSlot(new SlotItemHandler(tradingPost.getInventory(), rowX + rowY * 9, 8 + rowX * 18, 83 + rowY * 18));

                }
            }
        }

        // Player Inventory
        addPlayerInventory(playerInv, 152);
    }

    @Override
    public boolean stillValid(Player player) {
        if (tradingPost == null) {
            return false;
        }

        BlockPos pos = tradingPost.getBlockPos();
        double distanceSq = player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        return player.level().getBlockEntity(pos) == tradingPost && distanceSq <= 64.0
                && (player.level().isClientSide || com.ashley.ceconomy.api.security.SecurityHelper.canAccess(
                        player, tradingPost, com.ashley.ceconomy.api.security.SecurityAction.CONFIGURE));
    }

    @Override
    public int getContainerSize() {
        return 27;
    }

    public TradingPostBlockEntity getTradingPost() {
        return tradingPost;
    }

    private static BlockEntity getBlockEntity(Level level, BlockPos pos) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof TradingPostBlockEntity) {
            return blockEntity;
        }
        CEconomyMain.LOGGER.warn("EditTradeScreenHandler: Block entity at " + pos + " is not an instance of TradingPostBlockEntity ("
                + (blockEntity == null ? "null" : blockEntity.getClass().getSimpleName())
                + "); opening menu with a null trading post");
        return null;
    }
}
