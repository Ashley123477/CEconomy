package com.ashley.ceconomy.event.listener;

import com.ashley.ceconomy.api.security.ISecuredBlock;
import com.ashley.ceconomy.api.security.SecurityHelper;
import com.ashley.ceconomy.api.security.SecurityAction;
import com.ashley.ceconomy.main.CEconomyMain;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import com.ashley.ceconomy.block.entity.BankBlockEntity;

@EventBusSubscriber(modid = "ceconomy")
public class BlockBreakListener {

    /** Authoritative check at removal, including balances changed after mining began. */
    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof Level level) || level.isClientSide) return;
        String denial = breakDenial(level, event.getPos(), event.getPlayer());
        if (denial != null) {
            event.setCanceled(true);
            event.getPlayer().displayClientMessage(Component.translatable(denial).withStyle(ChatFormatting.RED), true);
        }
    }

    private static String breakDenial(Level level, BlockPos pos, Player player) {
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity instanceof ISecuredBlock secured
                && !SecurityHelper.canAccess(player, secured, SecurityAction.BREAK)) {
            return "error.ceconomy.security.cant_break";
        }
        // Shift-clicking in creative deliberately overrides the funded-bank guard.
        if (entity instanceof BankBlockEntity bank && bank.getCurrencyInventory().getCurrency() != 0
                && !(player.isCreative() && player.isShiftKeyDown())) {
            return "error.ceconomy.bank.empty_before_break";
        }
        return null;
    }

    @SubscribeEvent
    public static void onBlockLeftClick(PlayerInteractEvent.LeftClickBlock event) {
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        Player player = event.getEntity();

        if (!level.isClientSide) {
            String denial = breakDenial(level, pos, player);
            if (denial != null) {
                player.displayClientMessage(Component.translatable(denial).withStyle(ChatFormatting.RED), true);
                event.setCanceled(true);
            }
        }
    }
}
