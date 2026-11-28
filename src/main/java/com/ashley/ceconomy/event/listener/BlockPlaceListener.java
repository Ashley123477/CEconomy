package com.ashley.ceconomy.event.listener;

import com.ashley.ceconomy.block.entity.base.CurrencyNetworkBlockEntity;
import com.ashley.ceconomy.api.security.SecurityAction;
import com.ashley.ceconomy.api.security.SecurityHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

@EventBusSubscriber(modid = "ceconomy")
public class BlockPlaceListener {

    @SubscribeEvent
    public static void onBlockPlaced(BlockEvent.EntityPlaceEvent event) {
        // Ensure the entity placing the block is a player
        if (!(event.getEntity() instanceof Player player)) return;

        // Ensure the level is an instance of Level
        if (!(event.getLevel() instanceof Level level)) return;

        BlockPos placedPos = event.getPos();

        // Check if the placed block is a network block
        BlockEntity blockEntity = level.getBlockEntity(placedPos);
        if (!(blockEntity instanceof CurrencyNetworkBlockEntity placedNetworkBlock)) return;

        // Iterate through nearby positions to check for conflicting networks
        for (BlockPos nearbyPos : BlockPos.betweenClosed(
                placedPos.offset(-1, -1, -1),
                placedPos.offset(1, 1, 1))) {

            if (nearbyPos.equals(placedPos)) continue;

            BlockEntity nearbyEntity = level.getBlockEntity(nearbyPos);
            if (nearbyEntity instanceof CurrencyNetworkBlockEntity nearbyNetworkBlock) {
                if (!SecurityHelper.canAccess(player, nearbyNetworkBlock, SecurityAction.EXTEND_NETWORK)) {
                    // Cancel placement if the player doesn't own the nearby block
                    player.displayClientMessage(
                            Component.translatable("error.ceconomy.network.invalid_place").withStyle(ChatFormatting.RED),
                            true
                    );
                    event.setCanceled(true);
                    return;
                }
            }
        }
    }
}
