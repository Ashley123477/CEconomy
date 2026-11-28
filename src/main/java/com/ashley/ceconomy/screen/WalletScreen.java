package com.ashley.ceconomy.screen;
import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.api.currency.inventory.ItemCurrencyInventory;
import com.ashley.ceconomy.api.item.ValuableItem;
import com.ashley.ceconomy.api.item.ValuableItemHelper;
import com.ashley.ceconomy.item.WalletItem;
import com.ashley.ceconomy.packet.WalletWithdrawPacket;
import com.ashley.ceconomy.screen.handler.WalletScreenHandler;
import com.ashley.ceconomy.registry.ValuableItemReloadListener;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;

public class WalletScreen extends AbstractContainerScreen<WalletScreenHandler> {

    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ceconomy", "textures/gui/wallet.png");

    private final ItemStack walletStack;
    private ItemCurrencyInventory walletCurrencyInv;
    private List<ValuableItem> outputItemList;
    private List<ValuableItem> catalogSnapshot;
    private int outputItemIndex = 0;

    public WalletScreen(WalletScreenHandler handler, Inventory inventory, Component title) {
        super(handler, inventory, Component.translatable("container.wallet"));
        this.imageHeight = 159;
        this.inventoryLabelY = 66;

        walletStack = handler.getWalletStack();
        outputItemList = ValuableItemHelper.getWalletOutputItemList();
        catalogSnapshot = ValuableItemReloadListener.getValuableItems();

        if (walletStack.getItem() instanceof WalletItem walletItem) {
            walletCurrencyInv = walletItem.getCurrencyInventory(walletStack);
        }
    }

    public static String insertCommasForLong(long amount) {
        DecimalFormat formatter = new DecimalFormat("#,###");
        return formatter.format(amount);
    }

    @Override
    protected void init() {
        super.init();

        int x = this.leftPos + 145; // Button X position
        int y = this.topPos + 34;  // Button Y position

        // Add CustomButton with dynamic tooltip and withdrawal logic
        this.addRenderableWidget(new CustomButton(
                x, y, 19, 20, // Button size and position
                ResourceLocation.fromNamespaceAndPath("ceconomy", "textures/gui/gui_textures.png"), // Texture path
                0, 15, 34, // Texture coordinates: X, default Y, hover Y
                19, 18, // Texture dimensions
                () -> {
                    // Calculate withdrawal amount based on key presses
                    refreshOutputs();
                    if (outputItemList.isEmpty()) return;
                    int withdrawalAmount = getDynamicWithdrawAmount();
                    ValuableItem itemValue = outputItemList.get(outputItemIndex);
                    long cost;
                    try { cost = Math.multiplyExact(itemValue.getValue(), (long) withdrawalAmount); }
                    catch (ArithmeticException overflow) { return; }
                    if (cost <= 0 || walletCurrencyInv == null || !walletCurrencyInv.canWithdrawCurrency(cost)) {
                        // Use the player from the handler instead of Minecraft.getInstance()
                        if (this.menu.getPlayer() != null) {
                            this.menu.getPlayer().displayClientMessage(Component.translatable("error.ceconomy.insufficient_funds"), true);
                        }
                    } else {
                        WalletWithdrawPacket.send(itemValue, withdrawalAmount); }
                    },
                this::withdrawalTooltip,
                this.font, // Pass the font
                Minecraft.getInstance().getSoundManager() // Pass the SoundManager instance
        ));

    }

    /**
     * Calculates the withdrawal amount based on modifier keys (Shift and Ctrl).
     *
     * @return The calculated withdrawal amount.
     */
    private int getDynamicWithdrawAmount() {
        return withdrawalAmount(Screen.hasControlDown(), Screen.hasShiftDown());
    }

    static int withdrawalAmount(boolean control, boolean shift) {
        int amount;
        if (control && shift) {
            amount = 576;
        } else if (control) {
            amount = 64;
        } else if (shift) {
            amount = 16;
        } else {
            amount = 1;
        }
        return amount;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        super.render(graphics, mouseX, mouseY, partialTicks);
        renderFinalTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTicks, int mouseX, int mouseY) {
        refreshOutputs();
        // Draw the background texture
        graphics.blit(TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight);

        // Render the output item
        if (!outputItemList.isEmpty()) {
            graphics.renderItem(getOutputStack(), this.leftPos + 127, this.topPos + 35);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        if (walletCurrencyInv != null) {
            Component balance = CurrencyHelper.formatCurrency(walletCurrencyInv.getCurrency(), false);
            graphics.drawString(font, balance, imageWidth / 2 - 16 - font.width(balance) / 2, 39, 0x404040, false);
        }
    }

    private List<Component> withdrawalTooltip() {
        ItemStack stack = getOutputStack();
        ValuableItem selected = stack.isEmpty() ? null : ValuableItemHelper.getItemValue(stack.getItem());
        return withdrawalTooltip(stack, selected, getDynamicWithdrawAmount(), Screen.hasAltDown());
    }

    static List<Component> withdrawalTooltip(ItemStack stack, ValuableItem selected, int amount, boolean alt) {
        List<Component> lines = new ArrayList<>();
        if (stack.isEmpty() || selected == null) {
            lines.add(Component.translatable("text.ceconomy.withdraw"));
            lines.add(Component.translatable("tooltip.ceconomy.wallet.empty").withStyle(ChatFormatting.GRAY));
        } else {
            try {
                long cost = Math.multiplyExact(selected.getValue(), (long) amount);
                lines.add(Component.translatable("tooltip.ceconomy.wallet.withdraw", amount,
                        CurrencyHelper.formatCurrency(cost, true)));
            } catch (ArithmeticException overflow) {
                lines.add(Component.translatable("text.ceconomy.withdraw"));
                lines.add(Component.translatable("tooltip.ceconomy.wallet.cost_overflow").withStyle(ChatFormatting.GRAY));
            }
        }
        ScreenTooltips.addInfo(lines, alt, Component.translatable("tooltip.ceconomy.wallet.modifiers"));
        return lines;
    }

    private List<Component> selectorTooltip() {
        ItemStack stack = getOutputStack();
        ValuableItem selected = stack.isEmpty() ? null : ValuableItemHelper.getItemValue(stack.getItem());
        return selectorTooltip(stack, selected, Screen.hasAltDown());
    }

    static List<Component> selectorTooltip(ItemStack stack, ValuableItem selected, boolean alt) {
        List<Component> lines = new ArrayList<>();
        if (stack.isEmpty()) {
            lines.add(Component.translatable("tooltip.ceconomy.wallet.selector"));
            lines.add(Component.translatable("tooltip.ceconomy.wallet.empty").withStyle(ChatFormatting.GRAY));
        } else {
            lines.add(stack.getHoverName());
            if (selected != null) lines.add(CurrencyHelper.formatCurrency(selected.getValue(), true)
                    .withStyle(ChatFormatting.GRAY));
        }
        ScreenTooltips.addInfo(lines, alt, Component.translatable("tooltip.ceconomy.wallet.scroll"));
        return lines;
    }
    private boolean isOverSelector(double mouseX, double mouseY) {
        return ScreenTooltips.contains(mouseX, mouseY, leftPos + 126, topPos + 16, 18, 54);
    }

    private void renderFinalTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        for (var child : children()) {
            if (child instanceof CustomButton button) {
                List<Component> lines = button.getTooltipAt(mouseX, mouseY);
                if (!lines.isEmpty()) {
                    ScreenTooltips.render(graphics, font, lines, mouseX, mouseY);
                    return;
                }
            }
        }
        if (isOverSelector(mouseX, mouseY)) {
            ScreenTooltips.render(graphics, font, selectorTooltip(), mouseX, mouseY);
            return;
        }
        if (walletCurrencyInv != null) {
            Component balance = CurrencyHelper.formatCurrency(walletCurrencyInv.getCurrency(), false);
            int textWidth = font.width(balance);
            if (ScreenTooltips.contains(mouseX, mouseY,
                    leftPos + imageWidth / 2 - 16 - textWidth / 2, topPos + 39, textWidth, font.lineHeight)) {
                ScreenTooltips.render(graphics, font, List.of(CurrencyHelper.formatCurrency(
                        walletCurrencyInv.getCurrency(), true).withStyle(ChatFormatting.GOLD)), mouseX, mouseY);
                return;
            }
        }
        renderTooltip(graphics, mouseX, mouseY);
    }
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (isOverSelector(mouseX, mouseY)) {
            refreshOutputs();
            outputItemIndex = scrolledOutputIndex(outputItemIndex, outputItemList.size(), scrollY);
            return true;  // Event was handled, so we return true
        }

        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private ItemStack getOutputStack() {
        refreshOutputs();
        return ValuableItemHelper.walletOutputStack(outputItemList, outputItemIndex);
    }

    private void refreshOutputs() {
        List<ValuableItem> latest = ValuableItemReloadListener.getValuableItems();
        if (latest == catalogSnapshot) return;
        String selected = outputItemIndex >= 0 && outputItemIndex < outputItemList.size()
                ? outputItemList.get(outputItemIndex).getItemKey() : null;
        catalogSnapshot = latest;
        outputItemList = ValuableItemHelper.getWalletOutputItemList();
        outputItemIndex = 0;
        for (int i = 0; i < outputItemList.size(); i++) {
            if (outputItemList.get(i).getItemKey().equals(selected)) { outputItemIndex = i; break; }
        }
    }

    static int scrolledOutputIndex(int index, int size, double scrollY) {
        if (size <= 0 || scrollY == 0) return index;
        int direction = scrollY > 0 ? 1 : -1;
        return (index + direction + size) % size;
    }

}
