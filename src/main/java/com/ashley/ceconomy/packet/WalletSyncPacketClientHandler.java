package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.screen.handler.WalletScreenHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public class WalletSyncPacketClientHandler {

    // Method that handles client-specific logic for updating the wallet state
    public static void handleClient(ItemStack walletStack, long currency) {
        Player player = Minecraft.getInstance().player;

        if (player != null && player.containerMenu instanceof WalletScreenHandler handler) {
            handler.updateWalletState(walletStack, currency);

            if (CEconomyMain.isDebugMode()) {
                System.out.println("WalletSyncPacket: Updated wallet state on client -> " + currency);
            }
        } else {
            if (CEconomyMain.isDebugMode()) {
                System.out.println("WalletSyncPacket: Ignored because WalletScreenHandler is not open (Current: " +
                        (player.containerMenu != null ? player.containerMenu.getClass().getName() : "null") + ")");
            }
        }
    }
}
