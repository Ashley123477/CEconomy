package com.ashley.ceconomy.screen;

import com.ashley.ceconomy.api.currency.inventory.EnderCurrencyInventory;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.packet.EnderBankDepositPacket;
import com.ashley.ceconomy.packet.EnderBankWithdrawPacket;
import com.ashley.ceconomy.registry.BlockRegistry;
import com.ashley.ceconomy.screen.handler.EnderBankScreenHandler;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

public class EnderBankScreen extends AbstractBankScreen<EnderBankScreenHandler> {

    private final EnderCurrencyInventory enderCurrencyInventory;

    public EnderBankScreen(EnderBankScreenHandler handler, Inventory inventory, Component title) {
        super(handler, inventory, title);
        this.enderCurrencyInventory = handler.getEnderCurrencyInventory();
    }

    @Override
    protected void init() {
        super.init();
        this.inventoryLabelY = 78;
    }

    @Override
    public long getCurrency() {
        return menu.getEnderCurrencyInventory().getCurrency();
    }

    @Override
    public long getCurrencyCapacity() {
        return menu.getEnderCurrencyInventory().getCurrencyCapacity();
    }

    @Override
    public void deposit(long amount) {
        if (CEconomyMain.isDebugMode()) {
            System.out.println("Attempting to deposit: " + amount);
        }
        EnderBankDepositPacket.send(amount);
    }

    @Override
    public void withdraw(long amount) {
        if (CEconomyMain.isDebugMode()) {
            System.out.println("Attempting to withdraw: " + amount);
        }
        EnderBankWithdrawPacket.send(amount);
    }

    @Override
    public Block getBankToRender() {
        return BlockRegistry.ENDER_BANK.get();
    }

    @Override
    public ItemStack getWalletStack() {
        return menu.getSlot(0).getItem(); // Assuming the wallet is in slot 0
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTicks, int mouseX, int mouseY) {
        super.renderBg(graphics, partialTicks, mouseX, mouseY);

        // Render the Ender Bank as a ghost item
        ItemStack enderBankItemStack = new ItemStack(BlockRegistry.ENDER_BANK.get());
        int x = this.leftPos + 134;
        int y = this.topPos + 56;
        graphics.renderItem(enderBankItemStack, x, y);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        // Call the parent class to render the default labels
        super.renderLabels(graphics, mouseX, mouseY);

        // Draw the title ("Ender Bank") in the top-left corner
        graphics.drawString(this.font, this.title.getString(), 8, 6, 0x404040, false);
    }
}

