package com.ashley.ceconomy.screen;

import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.api.screen.FakeSlotWidget;
import com.ashley.ceconomy.api.screen.ImageButtonWidget;
import com.ashley.ceconomy.api.screen.ScreenErrorSystem;
import com.ashley.ceconomy.api.screen.handler.BaseScreen;
import com.ashley.ceconomy.api.screen.handler.DrawSystem;
import com.ashley.ceconomy.api.screen.handler.ScrollableLongField;
import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.ceconomy.config.CEconomyConfig;
import com.ashley.ceconomy.main.CEconomyRef;
import com.ashley.ceconomy.packet.*;
import com.ashley.ceconomy.registry.PacketRegistry;
import com.ashley.ceconomy.screen.handler.EditTradeScreenHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public class EditTradeScreen extends BaseScreen<EditTradeScreenHandler> {

    private final TradingPostBlockEntity tradingPost;

    private ImageButtonWidget btnToggleBuyMode;
    private ImageButtonWidget btnBroadcast;
    private net.minecraft.client.gui.components.Button visibilityButton;

    private ScrollableLongField tradeAmount;
    private ScrollableLongField tradePrice;

    private ImageButtonWidget btnResetTradeAmount;
    private ImageButtonWidget btnResetTradePrice;

    private FakeSlotWidget tradeStackSlot;

    private ScreenErrorSystem errorSystem;

    private static final ResourceLocation GUI_TEXTURE = ResourceLocation.fromNamespaceAndPath(CEconomyRef.MOD_ID, "textures/gui/edit_trade.png");
    private static final ResourceLocation GUI_TEXTURES = ResourceLocation.fromNamespaceAndPath("ceconomy", "textures/gui/gui_textures.png");

    public EditTradeScreen(EditTradeScreenHandler handler, Inventory inventory, Component title) {
        super(handler, inventory, title);

        this.imageHeight = 232;
        this.inventoryLabelY = 141;

        this.tradingPost = handler.getTradingPost();
    }

    @Override
    public void onClose() {
        // Send while the edit menu is still the player's active server menu.
        // (The sync methods no-op when the trading post is null, e.g. a graceful
        // auto-close of a menu whose block entity is gone.)
        syncTradeAmount();
        syncTradePrice();
        super.onClose();
        if (CEconomyMain.isDebugMode() && tradeAmount != null) {
            System.out.println("[onClose DEBUG]: Synced trade amount and price to server: " + tradeAmount.getValue());
        }
    }

    @Override
    protected void init() {
        super.init();

        errorSystem = new ScreenErrorSystem(width / 2, topPos + 20);
        if (tradingPost != null) {
            visibilityButton = addRenderableWidget(net.minecraft.client.gui.components.Button.builder(
                    visibilityLabel(), button -> {
                        boolean hidden = !tradingPost.isHiddenFromFind();
                        net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                                new TradingPostVisibilityPacket(tradingPost.getBlockPos(), hidden));
                        tradingPost.setHiddenFromFind(hidden);
                        button.setMessage(visibilityLabel());
                    }).bounds(leftPos + 8, topPos + 18, 66, 18).build());
            visibilityButton.setTooltip(Tooltip.create(Component.translatable("text.ceconomy.find_visibility_help")));
        }

        // When the trading post block entity is null (client-constructed menu whose
        // block is already gone), skip widgets that need it; the menu auto-closes.
        if (tradingPost != null) {
            tradeStackSlot = addRenderableWidget(new FakeSlotWidget(
                    leftPos + 80,
                    topPos + 19,
                    tradingPost.getTradeStack(), // Fetch the updated trade stack
                    tradingPost,
                    (widget) -> syncFakeSlotWidget()
            ));
        }

        // Toggle Buy Mode button
        btnToggleBuyMode = addRenderableWidget(new ImageButtonWidget(
                (button) -> toggleBuyMode(), // OnPress action
                leftPos + 124, topPos + 18, // Position
                17, 17, // Size
                39, 54, // Default "S" texture (u, v)
                39, 73, // Hover "S with outline" texture (u, v)
                20, 54, // Clicked "B" texture (u, v)
                20, 73, // Hover "B with outline" texture (u, v)
                GUI_TEXTURES // Texture resource
        ));

        // Update the button to reflect the current buyMode state
        if (tradingPost != null) {
            updateBuyModeButtonState(tradingPost.isBuyMode());
        }


        // Broadcast button if enabled in config
        if (CEconomyConfig.COMMON.tradingPostBroadcast.get()) { // Call .get() to retrieve the boolean value
            btnBroadcast = addRenderableWidget(new ImageButtonWidget(
                    (button) -> broadcast(),           // OnPress lambda
                    leftPos + 146, topPos + 18,        // Position
                    17, 17,                            // Width and height
                    77, 54,                            // Default: texture (u, v)
                    77, 73,                            // Hovered: hovered (u, v)
                    77, 54,                            // Clicked: Same as default
                    77, 73,                            // Hovered Clicked: Same as hovered
                    GUI_TEXTURES                       // Texture resource
            ));
        }

        // Trade Amount Scrollable Field
        if (tradingPost != null) {
            tradeAmount = new ScrollableLongField(
                    tradingPost.getTradeAmount(),
                    1,
                    1728,
                    1000,
                    leftPos + (imageWidth / 2) - 30,
                    topPos + 42,
                    60,
                    11,
                    this::syncTradeAmount,
                    false
            );
            tradeAmount.setShowCurrentValue(false);

            // Trade Price Scrollable Field
            tradePrice = new ScrollableLongField(
                    tradingPost.getTradePrice(),
                    0,
                    CEconomyConfig.COMMON.walletCurrencyCapacity.get(), // Call .get() to retrieve the long value
                    1000,
                    leftPos + (imageWidth / 2) - 30,
                    topPos + 63,
                    60,
                    11,
                    this::syncTradePrice,
                    true
            );
        }


        // Reset Trade Amount Button
        btnResetTradeAmount = addRenderableWidget(new ImageButtonWidget(
                (button) -> setTradeAmount(1),           // OnPress lambda
                leftPos + 124, topPos + 39,        // Position
                17, 17,                            // Width and height
                1, 54,                            // Default: R texture (u, v)
                1, 73,                            // Hovered: R hovered (u, v)
                1, 54,                            // Clicked: Same as default
                1, 73,                            // Hovered Clicked: Same as hovered
                GUI_TEXTURES                       // Texture resource
        ));

        // Reset Trade Price Button
        btnResetTradePrice = addRenderableWidget(new ImageButtonWidget(
                (button) -> setTradePrice(0),
                leftPos + 124, topPos + 60,
                17, 17,                            // Width and height
                1, 54,                            // Default: R texture (u, v)
                1, 73,                            // Hovered: R hovered (u, v)
                1, 54,                            // Clicked: Same as default
                1, 73,                            // Hovered Clicked: Same as hovered
                GUI_TEXTURES
        ));
    }

    private void toggleBuyMode() {
        if (tradingPost == null || tradeStackSlot == null) {
            return; // Null trading post (menu auto-closing); nothing to toggle.
        }
        if (CEconomyMain.isDebugMode()) {
            System.out.println("[ToggleBuyMode DEBUG]: Current tradeStack in FakeSlotWidget: " + tradeStackSlot.getItemStack());
        }
        ItemStack currentStack = tradeStackSlot.getItemStack();

        // Send a C2S packet to toggle buyMode on the server
        TradingPostSetBuyModeC2SPacket.send(tradingPost.getBlockPos(), !tradingPost.isBuyMode());

        // Preemptively update the local state for instant feedback
        tradingPost.setBuyMode(!tradingPost.isBuyMode());

        // Update the button's appearance to reflect the new state
        updateBuyModeButtonState(tradingPost.isBuyMode());

        // Dynamically update the button in the linked BulkTradeScreen
        if (Minecraft.getInstance().screen instanceof BulkTradeScreen bulkTradeScreen) {
            bulkTradeScreen.updateTradeButtonState();
        }

        // Restore the current stack to prevent unintended clearing
        tradeStackSlot.setItemStack(currentStack);
    }








    public void updateBuyModeButtonState(boolean isBuyMode) {
        btnToggleBuyMode.setToggled(isBuyMode); // Assuming `ImageButtonWidget` uses `setToggled`
    }

    private Component visibilityLabel() {
        return Component.translatable(tradingPost.isHiddenFromFind()
                ? "text.ceconomy.find_hidden" : "text.ceconomy.find_listed");
    }

    private void broadcast() {
        if (tradingPost == null || tradeStackSlot == null) {
            return; // Null trading post (menu auto-closing); nothing to broadcast.
        }
        ItemStack currentStack = tradeStackSlot.getItemStack();

        // Check if broadcast is allowed
        if (tradingPost.getBroadcastDelayTicks() > 0) {
            int secondsRemaining = tradingPost.getBroadcastDelayTicks() / 20; // Convert ticks to seconds

            // Create the error message with red text
            Component errorMessage = Component.translatable("text.ceconomy.broadcast_error", secondsRemaining)
                    .setStyle(Style.EMPTY.withColor(0xFF5555)); // Red color

            // Send the message to the player's chat
            Minecraft.getInstance().player.displayClientMessage(errorMessage, false); // false: displays in the chat

            return;
        }
        if (CEconomyMain.isDebugMode()) {
            System.out.println("[Broadcast DEBUG]: Broadcasting with tradeStack: " + currentStack);
        }
        // Send broadcast packet
        TradingPostBroadcastC2SPacket.sendToServer(tradingPost.getBlockPos());

        // Restore the stack to avoid unintended clearing
        tradeStackSlot.setItemStack(currentStack);
        if (CEconomyMain.isDebugMode()) {
            System.out.println("[Broadcast DEBUG]: Broadcast packet sent, slot state preserved.");
        }
    }


    private void setTradeAmount(int amount) {
        if (tradeAmount != null) {
            tradeAmount.setValue(amount);
        }
    }



    private void setTradePrice(long price) {
        if (tradePrice != null) {
            tradePrice.setValue(price);
        }
    }

    private void syncTradeAmount() {
        if (tradingPost == null || tradeAmount == null) {
            return;
        }
        TradingPostSetTradeAmountC2SPacket.send(tradingPost.getBlockPos(), (int) tradeAmount.getValue());
    }

    private void syncTradePrice() {
        if (tradingPost == null || tradePrice == null) {
            return;
        }
        TradingPostSetTradePriceC2SPacket.send(tradingPost.getBlockPos(), tradePrice.getValue());
    }

    // Sync the state of the FakeSlotWidget with the TradingPostBlockEntity
    private void syncFakeSlotWidget() {
        if (tradingPost == null || tradeStackSlot == null) {
            return;
        }
        ItemStack widgetStack = tradeStackSlot.getItemStack();
        ItemStack tradingPostStack = tradingPost.getTradeStack();

        // Sync only if stacks differ
        if (!ItemStack.matches(widgetStack, tradingPostStack)) {
            if (CEconomyMain.isDebugMode()) {
                System.out.println("syncFakeSlotWidget() - Sending C2S packet with stack: " + widgetStack);
            }
            TradingPostSetTradeStackC2SPacket.send(tradingPost.getBlockPos(), widgetStack);
        } else {
            if (CEconomyMain.isDebugMode()) {
                System.out.println("syncFakeSlotWidget() - Stacks already match, skipping sync.");
            }
        }
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
        super.renderBackground(guiGraphics, mouseX, mouseY, partialTicks);

        // Render static elements like background gradients or textures if necessary
        // This is a placeholder if I want to include custom background rendering
    }


    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
        super.renderBackground(guiGraphics, mouseX, mouseY, partialTicks); // Render the background

        super.render(guiGraphics, mouseX, mouseY, partialTicks); // Render all widgets and base components
        if (visibilityButton != null) visibilityButton.setMessage(visibilityLabel());

        if (errorSystem != null) {
            errorSystem.render(guiGraphics, new DrawSystem(font, leftPos, topPos));
        }


        // Draw static labels at fixed positions
        Component amountText = Component.translatable("text.ceconomy.amount");
        guiGraphics.drawString(
                this.font,
                amountText,
                leftPos + 18, // Fixed X position relative to GUI
                topPos + 44,  // Fixed Y position relative to GUI
                4210752,
                false
        );

        Component priceText = Component.translatable("text.ceconomy.price");
        guiGraphics.drawString(
                this.font,
                priceText,
                leftPos + 26, // Fixed X position relative to GUI
                topPos + 65,  // Fixed Y position relative to GUI
                4210752,
                false
        );

        // Render ScrollableLongField components
        if (tradeAmount != null) {
            tradeAmount.render(guiGraphics, mouseX, mouseY);
        }
        if (tradePrice != null) {
            tradePrice.render(guiGraphics, mouseX, mouseY);
        }

        // Render tooltips for buttons
        if (btnToggleBuyMode != null) {
            btnToggleBuyMode.setTooltip(btnToggleBuyMode.isToggled()
                    ? Tooltip.create(Component.translatable("text.ceconomy.selling_capital"))
                    : Tooltip.create(Component.translatable("text.ceconomy.buying_capital")));
        }

        if (btnBroadcast != null) {
            btnBroadcast.setTooltip(Tooltip.create(Component.translatable("text.ceconomy.broadcast")));
        }

        if (btnResetTradeAmount != null) {
            btnResetTradeAmount.setTooltip(Tooltip.create(Component.translatable("text.ceconomy.reset_amount")));
        }
        if (btnResetTradePrice != null) {
            btnResetTradePrice.setTooltip(Tooltip.create(Component.translatable("text.ceconomy.reset_price")));
        }

        // Render tooltips (if any)
        this.renderTooltip(guiGraphics, mouseX, mouseY);
    }



    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        // Check if the mouse is hovering over tradeAmount
        if (tradeAmount != null && tradeAmount.isHovered((int) mouseX, (int) mouseY)) {
            return tradeAmount.mouseScrolled(scrollY, Screen.hasShiftDown());
        }

        // Check if the mouse is hovering over tradePrice
        if (tradePrice != null && tradePrice.isHovered((int) mouseX, (int) mouseY)) {
            return tradePrice.mouseScrolled(scrollY, Screen.hasShiftDown());
        }

        // Fallback to the superclass method with updated parameters
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public ResourceLocation getTexture() {
        return GUI_TEXTURE;
    }
}
