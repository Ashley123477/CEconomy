package com.ashley.ceconomy.packet;

import com.ashley.ceconomy.block.entity.BankBlockEntity;
import com.ashley.ceconomy.main.CEconomyMain;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

public class BankSyncPacketClientHandler {

    public static void handleClient(BlockPos bankPos, long currency, int remainingDeposit) {
        Level level = Minecraft.getInstance().level;
        if (level == null) return;

        BlockEntity blockEntity = level.getBlockEntity(bankPos);
        if (blockEntity instanceof BankBlockEntity bank) {
            // Update the currency
            bank.getCurrencyInventory().setCurrency(currency);
            // Use the setter to update remainingDeposit
            bank.setRemainingDeposit(remainingDeposit);

            // Notify the block state change
            level.sendBlockUpdated(bank.getBlockPos(), bank.getBlockState(), bank.getBlockState(), 3);

            if (CEconomyMain.isDebugMode()) {
                System.out.println("BankSyncPacket: Updated bank state on client");
            }
        } else {
            if (CEconomyMain.isDebugMode()) {
                System.out.println("BankSyncPacket: BlockEntity at position is not a BankBlockEntity");
            }
        }
    }
}
