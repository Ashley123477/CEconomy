package com.ashley.ceconomy.screen;

import com.ashley.ceconomy.api.currency.inventory.ItemCurrencyInventory;
import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.api.screen.handler.BaseScreenHandler;

import com.ashley.ceconomy.api.screen.handler.ScrollableLongField;
import com.ashley.ceconomy.config.CEconomyConfig;
import com.ashley.ceconomy.item.WalletItem;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.main.CEconomyRef;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.ArrayList;

public abstract class AbstractBankScreen<T extends BaseScreenHandler> extends AbstractContainerScreen<T> {

    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "textures/gui/bank.png");
    protected ScrollableLongField transactionAmount;

    public AbstractBankScreen(T handler, Inventory inventory, Component title) {
        super(handler, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 171;
    }

    public abstract long getCurrency();

    public abstract long getCurrencyCapacity();

    public abstract void deposit(long amount);

    public abstract void withdraw(long amount);

    public abstract ItemStack getWalletStack();

    public abstract Block getBankToRender();

    @Override
    protected void init() {
        super.init();

        long bankCapacity = CEconomyConfig.COMMON.bankCurrencyCapacity.get(); // Get the maximum bank capacity from the config

        transactionAmount = new ScrollableLongField(
                1,                        // Initial value
                1,                        // Minimum value
                bankCapacity,             // Maximum value
                bankCapacity,             // Maximum step size
                leftPos + 58,             // X position
                topPos + 40,              // Y position
                60,                       // Width of the field
                11,                       // Height of the field
                () -> {
                    if (CEconomyMain.isDebugMode()) {
                        System.out.println("Transaction Amount Changed: " + transactionAmount.getValue());
                    }
                },
                true
        );

        int depositButtonX = leftPos + 38;
        int withdrawButtonX = leftPos + 119;
        int buttonY = topPos + 36;

        this.addRenderableWidget(new CustomButton(
                depositButtonX, buttonY, 19, 18,
                 ResourceLocation.fromNamespaceAndPath("ceconomy", "textures/gui/gui_textures.png"),
                38, 15, 34,
                19, 18,
                () -> {
                    if (transactionAmount != null) {
                        deposit(transactionAmount.getValue());
                    }
                },
                () -> transferTooltip(true),
                this.font,
                Minecraft.getInstance().getSoundManager()
        ));

        this.addRenderableWidget(new CustomButton(
                withdrawButtonX, buttonY, 19, 18,
                 ResourceLocation.fromNamespaceAndPath("ceconomy", "textures/gui/gui_textures.png"),
                19, 15, 34,
                19, 18,
                () -> {
                    if (transactionAmount != null) {
                        withdraw(transactionAmount.getValue());
                    }
                },
                () -> transferTooltip(false),
                this.font,
                Minecraft.getInstance().getSoundManager()
        ));
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTicks, int mouseX, int mouseY) {
        RenderSystem.setShaderTexture(0, TEXTURE);
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);

        if (!getWalletStack().isEmpty() && getWalletStack().getItem() instanceof WalletItem walletItem) {
            ItemCurrencyInventory walletCurrencyInv = walletItem.getCurrencyInventory(getWalletStack());
            drawBalance(graphics, walletCurrencyInv.getCurrency(), leftPos + imageWidth / 2, topPos + 24);
        }

        if (transactionAmount != null) {
            transactionAmount.renderValue(graphics);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (transactionAmount != null && transactionAmount.isHovered((int) mouseX, (int) mouseY)) {
            return transactionAmount.mouseScrolled(scrollY, Screen.hasShiftDown());
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);

        drawBalance(graphics, getCurrency(), imageWidth / 2, 61);
    }

    private void drawBalance(GuiGraphics graphics, long currency, int x, int y) {
        Component text = CurrencyHelper.formatCurrency(currency, false);
        graphics.drawString(font, text, x - font.width(text) / 2, y, 0x404040, false);
    }

    private List<Component> transferTooltip(boolean deposit) {
        return transferTooltip(deposit, transactionAmount.getValue(),
                getWalletStack().getItem() instanceof WalletItem, Screen.hasAltDown());
    }

    static List<Component> transferTooltip(boolean deposit, long amount, boolean hasWallet, boolean alt) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(deposit ? "tooltip.ceconomy.bank.deposit_amount"
                : "tooltip.ceconomy.bank.withdraw_amount", CurrencyHelper.formatCurrency(amount, true)));
        if (!hasWallet) {
            lines.add(Component.translatable("tooltip.ceconomy.bank.no_wallet").withStyle(ChatFormatting.GRAY));
        }
        ScreenTooltips.addInfo(lines, alt,
                Component.translatable(deposit ? "tooltip.ceconomy.bank.deposit" : "tooltip.ceconomy.bank.withdraw"),
                Component.translatable("tooltip.ceconomy.bank.adjust"));
        return lines;
    }

    private List<Component> amountTooltip() {
        return amountTooltip(transactionAmount.getValue(), transactionAmount.getStep(), Screen.hasAltDown());
    }

    static List<Component> amountTooltip(long amount, long step, boolean alt) {
        List<Component> lines = new ArrayList<>();
        lines.add(CurrencyHelper.formatCurrency(amount, true));
        lines.add(Component.translatable("tooltip.ceconomy.bank.step", CurrencyHelper.formatCurrency(step, true))
                .withStyle(ChatFormatting.GRAY));
        ScreenTooltips.addInfo(lines, alt,
                Component.translatable("tooltip.ceconomy.bank.scroll"),
                Component.translatable("tooltip.ceconomy.bank.shift_scroll"));
        return lines;
    }
    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        super.render(graphics, mouseX, mouseY, partialTicks);
        // One tooltip, after the container has restored its screen-coordinate pose
        for (var child : children()) {
            if (child instanceof CustomButton button) {
                List<Component> lines = button.getTooltipAt(mouseX, mouseY);
                if (!lines.isEmpty()) {
                    ScreenTooltips.render(graphics, font, lines, mouseX, mouseY);
                    return;
                }
            }
        }
        if (transactionAmount != null && transactionAmount.isHovered(mouseX, mouseY)) {
            ScreenTooltips.render(graphics, font, amountTooltip(), mouseX, mouseY);
            return;
        }
        if (ScreenTooltips.contains(mouseX, mouseY, leftPos + 57, topPos + 58, 62, 12)) {
            ScreenTooltips.render(graphics, font, List.of(CurrencyHelper.formatCurrency(getCurrency(), true)
                    .withStyle(ChatFormatting.GOLD)), mouseX, mouseY);
            return;
        }
        ItemStack wallet = getWalletStack();
        if (wallet.getItem() instanceof WalletItem walletItem) {
            long balance = walletItem.getCurrencyInventory(wallet).getCurrency();
            int textWidth = font.width(CurrencyHelper.formatCurrency(balance, false));
            if (ScreenTooltips.contains(mouseX, mouseY,
                    leftPos + imageWidth / 2 - textWidth / 2, topPos + 24, textWidth, font.lineHeight)) {
                ScreenTooltips.render(graphics, font, List.of(CurrencyHelper.formatCurrency(balance, true)
                        .withStyle(ChatFormatting.GOLD)), mouseX, mouseY);
                return;
            }
        }
        renderTooltip(graphics, mouseX, mouseY);
    }
}
