package com.ashley.ceconomy.api.message;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.ChatFormatting;

public class OverlayMessageHelper {

    public static void displaySuccessMsg(MutableComponent text, Player player) {
        displayMsg(text.withStyle(ChatFormatting.GREEN), player);
    }

    public static void displayWarningMsg(MutableComponent text, Player player) {
        displayMsg(text.withStyle(ChatFormatting.YELLOW), player);
    }

    public static void displayErrorMsg(MutableComponent text, Player player) {
        displayMsg(text.withStyle(ChatFormatting.RED), player);
    }

    public static void displayMsg(MutableComponent text, Player player) {
        if (!player.level().isClientSide) {
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.displayClientMessage(text, true); // Sends a message to the player's action bar
            }
        }
    }

    public static void displaySuccessMsgClient(MutableComponent text, Player player) {
        displayMsgClient(text.withStyle(ChatFormatting.GREEN), player);
    }

    public static void displayWarningMsgClient(MutableComponent text, Player player) {
        displayMsgClient(text.withStyle(ChatFormatting.YELLOW), player);
    }

    public static void displayErrorMsgClient(MutableComponent text, Player player) {
        displayMsgClient(text.withStyle(ChatFormatting.RED), player);
    }

    public static void displayMsgClient(MutableComponent text, Player player) {
        if (player.level().isClientSide) {
            Minecraft.getInstance().gui.setOverlayMessage(text, false); // Displays the message as an overlay
        }
    }
}
