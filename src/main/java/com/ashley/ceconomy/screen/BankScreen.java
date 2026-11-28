package com.ashley.ceconomy.screen;

import com.ashley.ceconomy.api.currency.inventory.BlockCurrencyInventory;
import com.ashley.ceconomy.block.entity.BankBlockEntity;
import com.ashley.ceconomy.packet.BankDepositPacket;
import com.ashley.ceconomy.packet.BankWithdrawPacket;
import com.ashley.ceconomy.registry.BlockRegistry;
import com.ashley.ceconomy.screen.handler.BankScreenHandler;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.network.PacketDistributor;

public class BankScreen extends AbstractBankScreen<BankScreenHandler> {

    private final BankBlockEntity bank;
    private final BlockCurrencyInventory bankCurrencyInv;

    public BankScreen(BankScreenHandler handler, Inventory inventory, Component title) {
        super(handler, inventory, title);
        this.bank = handler.getBank();
        this.bankCurrencyInv = bank != null ? bank.getCurrencyInventory() : new BlockCurrencyInventory(0);
    }

    @Override
    protected void init() {
        super.init();
        this.inventoryLabelY = 78;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTicks, int mouseX, int mouseY) {
        // Render the background
        super.renderBg(graphics, partialTicks, mouseX, mouseY);

        // Render the BankBlock as a ghost item
        ItemStack bankBlockItemStack = new ItemStack(BlockRegistry.BANK_ITEM.get());
        int x = this.leftPos + 134;
        int y = this.topPos + 56;
        graphics.renderItem(bankBlockItemStack, x, y);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);

        // Render owner name
        if (bank != null) {
            String ownerName = bank.getSecurityProfile().getOwnerName();
            graphics.drawString(this.font, "Owner: " + ownerName, 57, 6, 0xFFFF8080);
        }
    }

    @Override
    public long getCurrency() {
        return bankCurrencyInv.getCurrency();
    }

    @Override
    public long getCurrencyCapacity() {
        return bankCurrencyInv.getCurrencyCapacity();
    }

    @Override
    public void deposit(long amount) {
        if (bank == null) {
            return; // Block entity gone (menu auto-closing); do not send a packet.
        }
        PacketDistributor.sendToServer(new BankDepositPacket(bank.getBlockPos(), amount));
    }

    @Override
    public void withdraw(long amount) {
        if (bank == null) {
            return; // Block entity gone (menu auto-closing); do not send a packet.
        }
        PacketDistributor.sendToServer(new BankWithdrawPacket(bank.getBlockPos(), amount));
    }

    @Override
    public ItemStack getWalletStack() {
        return bank != null ? bank.inventory.getStackInSlot(0) : ItemStack.EMPTY;
    }

    @Override
    public Block getBankToRender() {
        return BlockRegistry.BANK.get();
    }

}
