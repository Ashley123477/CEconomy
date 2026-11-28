package com.ashley.ceconomy.handler;

import com.ashley.ceconomy.api.currency.inventory.EnderCurrencyInventory;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.packet.EnderBankSyncPacket;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public class PlayerDataHandler {

    @SubscribeEvent
    public static void onPlayerSave(PlayerEvent.SaveToFile event) {
        Player player = event.getEntity();
        CompoundTag playerData = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);

        long currency = new EnderCurrencyInventory(player).getCurrency();
        playerData.putLong("EnderBankCurrency", currency);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, playerData);
    }

    @SubscribeEvent
    public static void onPlayerLoad(PlayerEvent.LoadFromFile event) {
        Player player = event.getEntity();
        CompoundTag playerData = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);

        // Initialize EnderBankCurrency if missing
        if (!playerData.contains("EnderBankCurrency")) {
            playerData.putLong("EnderBankCurrency", 0);
        }

        long currency = playerData.getLong("EnderBankCurrency");
        new EnderCurrencyInventory(player).setCurrency(currency);
        if (CEconomyMain.isDebugMode()) {
            System.out.println("Loading player currency: " + currency);
        }
    }


    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        Player player = event.getEntity();
        if (!player.level().isClientSide) {
            CompoundTag playerData = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
            long currency = playerData.getLong("EnderBankCurrency");

            // Sync player currency with their EnderCurrencyInventory
            EnderCurrencyInventory inventory = new EnderCurrencyInventory(player);
            inventory.setCurrency(currency);

            // Notify the client using EnderBankSyncPacket
            EnderBankSyncPacket.sendToClient((ServerPlayer) player, currency);
            if (CEconomyMain.isDebugMode()) {
                System.out.println("Currency loaded and synced: " + currency);
            }
        }
    }
}
