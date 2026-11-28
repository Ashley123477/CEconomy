package com.ashley.ceconomy.screen;

import com.ashley.ceconomy.api.sound.SoundHelper;
import com.ashley.ceconomy.api.sound.SoundProfile;
import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.api.currency.inventory.ItemCurrencyInventory;
import com.ashley.ceconomy.api.screen.ImageButtonWidget;
import com.ashley.ceconomy.api.screen.handler.BaseScreen;
import com.ashley.ceconomy.api.screen.handler.ScrollableLongField;
import com.ashley.ceconomy.config.CEconomyConfig;
import com.ashley.ceconomy.item.CheckItem;
import com.ashley.ceconomy.item.WalletItem;
import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.main.CEconomyRef;
import com.ashley.ceconomy.packet.CheckWritePacket;
import com.ashley.ceconomy.screen.handler.CheckScreenHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public class CheckScreen extends BaseScreen<CheckScreenHandler> {

    private final boolean inMainHand;
    private final ItemStack checkStack;

    private ScrollableLongField writeAmount;

    private ImageButtonWidget btnWrite;

    private static final ResourceLocation GUI_TEXTURE = ResourceLocation.fromNamespaceAndPath("ceconomy", "textures/gui/gui_textures.png");

    public CheckScreen(CheckScreenHandler handler, Inventory inventory, Component title) {
        super(handler, inventory, title);

        imageHeight = 151; // Fix: Set `imageHeight` to replace `backgroundHeight`
        inventoryLabelY = 59; // Fix: Set `inventoryLabelY` to replace `playerInventoryTitleY`

        inMainHand = handler.isMainHand();
        checkStack = handler.getCheckStack();
    }

    @Override
    protected void init() {
        super.init();

        long checkCapacity = CEconomyConfig.COMMON.checkCurrencyCapacity.get(); // Get the maximum check capacity from the config

        writeAmount = new ScrollableLongField(
                0,                        // Initial value
                0,                        // Minimum value
                checkCapacity,            // Maximum value
                checkCapacity,            // Maximum step size
                leftPos + (imageWidth / 2) - 30, // X position
                topPos + 30,              // Y position
                60,                       // Width of the field
                10,                       // Height of the field
                () -> {
                    if (CEconomyMain.isDebugMode()) {
                        System.out.println("Write Amount Changed: " + writeAmount.getValue());
                    }
                },
                true
        );

        btnWrite = addRenderableWidget(new ImageButtonWidget(
                (button) -> writeCheck(),          // OnPress action
                leftPos + 135, topPos + 25,        // Position
                19, 19,                            // Width and height
                57, 15,                            // Default state: (u, v) coordinates
                57, 34,                            // Hovered state: (u, v) coordinates
                76, 15,                            // Clicked state: (u, v) coordinates
                76, 34,                            // Hovered Clicked state: (u, v) coordinates
                GUI_TEXTURE                        // Texture resource
        ));

        btnWrite.setTooltip(Tooltip.create(Component.translatable("text.ceconomy.write_check")));
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(guiGraphics, mouseX, mouseY, partialTicks);
        super.render(guiGraphics, mouseX, mouseY, partialTicks);
        this.renderTooltip(guiGraphics, mouseX, mouseY);

        // Render error message if there is one
        if (errorSystem.hasError()) {
            Component errorMessage = errorSystem.getCurrentError()
                    .copy()
                    .setStyle(Style.EMPTY.withColor(ChatFormatting.RED.getColor())); // Apply red color
            int textWidth = font.width(errorMessage); // Calculate text width
            int centerX = leftPos + (175 / 2) - (textWidth / 2) - 8; // Adjust to the exact center of the GUI
            int tooltipY = topPos - 1; // Position slightly below the top
            guiGraphics.renderTooltip(font, errorMessage, centerX, tooltipY); // Render the tooltip
        }
    }







    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTicks, int mouseX, int mouseY) {
        super.renderBg(guiGraphics, partialTicks, mouseX, mouseY);

        if (writeAmount != null) {
            writeAmount.render(guiGraphics, mouseX, mouseY);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        super.renderLabels(guiGraphics, mouseX, mouseY);

        MutableComponent delta = Component.translatable("screen.scroll.change")
                .append(": ")
                .append(CurrencyHelper.formatCurrency(writeAmount.getStep(), true)
                        .append(" ").append(Component.translatable("screen.scroll.shift")));
        MutableComponent current = Component.translatable("screen.scroll.current")
                .append(": ")
                .append(CurrencyHelper.formatCurrency(writeAmount.getValue(), true).setStyle(Style.EMPTY.withColor(ChatFormatting.YELLOW)));

        // Only render static labels or additional information, no tooltips here
    }



    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (writeAmount != null && writeAmount.isHovered((int) mouseX, (int) mouseY)) {
            return writeAmount.mouseScrolled(scrollY, Screen.hasShiftDown());
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }







    private void writeCheck() {
        long amount = writeAmount.getValue();
        ItemStack walletStack = CurrencyHelper.getCurrentWallet(Minecraft.getInstance().player);

        if (walletStack.isEmpty()) {
                errorSystem.showError(Component.translatable("error.ceconomy.no_wallet"), 10);
            return;
        }

        ItemCurrencyInventory checkCurrencyInv = ((CheckItem) checkStack.getItem()).getCurrencyInventory(checkStack);
        ItemCurrencyInventory walletCurrencyInv = ((WalletItem) walletStack.getItem()).getCurrencyInventory(walletStack);

        if (amount <= 0) {

                errorSystem.showError(Component.translatable("error.ceconomy.invalid_amount"), 2);
            return;
        }

        if (!CurrencyHelper.canTransferCurrency(walletCurrencyInv, checkCurrencyInv, amount)) {

                errorSystem.showError(Component.translatable("error.ceconomy.insufficient_funds"), 2);
            return;
        }

        Minecraft.getInstance().player.connection.send(new CheckWritePacket(inMainHand, amount));


        SoundProfile profile = new SoundProfile(SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT);
        SoundHelper.playAtPlayer(Minecraft.getInstance().player, profile);

        onClose();
    }

    @Override
    public ResourceLocation getTexture() {
        return ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "textures/gui/check.png");
    }
}
