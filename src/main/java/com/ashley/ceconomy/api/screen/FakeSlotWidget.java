package com.ashley.ceconomy.api.screen;

import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.api.screen.handler.DrawSystem;
import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public class FakeSlotWidget extends AbstractWidget {

    private ItemStack stack;
    private final PressAction onPress;
    private final TradingPostBlockEntity tradingPost;
    private ItemStack lastSyncedStack = ItemStack.EMPTY; // Tracks the last synced state

    public FakeSlotWidget(int x, int y, ItemStack stack, TradingPostBlockEntity tradingPost, PressAction onPress) {
        super(x, y, 16, 16, Component.empty());
        this.stack = stack == null ? ItemStack.EMPTY : stack.copy();
        this.onPress = onPress;
        this.tradingPost = tradingPost;
        logDebug("FakeSlotWidget created with stack: " + this.stack);
    }

    @Override
    public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
        DrawSystem drawSystem = new DrawSystem(Minecraft.getInstance().font, 0, 0);
        drawSystem.drawItemWithTooltip(stack, getX(), getY(), mouseX, mouseY, guiGraphics);
    }

    public ItemStack getItemStack() {
        logDebug("getItemStack() called, returning: " + stack);
        return stack.isEmpty() ? ItemStack.EMPTY : stack.copy();
    }

    public void setItemStack(ItemStack stack) {
        if (!ItemStack.matches(this.stack, stack)) {
            this.stack = stack == null ? ItemStack.EMPTY : stack.copy();
            if (CEconomyMain.isDebugMode()) {
                System.out.println("setItemStack() - Updated stack to: " + this.stack);
            }
            // Trigger server sync if necessary
            syncWithServer();
        } else {
            if (CEconomyMain.isDebugMode()) {
                System.out.println("setItemStack() - No change detected, skipping update.");
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // Only process left-clicks
        if (button == 0) {
            // Check if the click is directly on this widget
            if (isMouseOver(mouseX, mouseY)) {
                Minecraft minecraft = Minecraft.getInstance();
                ItemStack cursorStack = minecraft.player.containerMenu.getCarried();

                if (!cursorStack.isEmpty()) {
                    // If the cursor is carrying an item, set it as the ghost stack
                    if (!ItemStack.matches(this.stack, cursorStack)) {
                        this.stack = cursorStack.copy();
                        this.stack.setCount(1); // Set as ghost stack
                        if (CEconomyMain.isDebugMode()) {
                            System.out.println("[FakeSlotWidget DEBUG]: Ghost stack set: " + this.stack);
                        }
                        syncWithServer();
                    }
                } else if (!this.stack.isEmpty()) {
                    // If the slot is clicked with an empty cursor, clear the slot
                    this.stack = ItemStack.EMPTY;
                    System.out.println("[FakeSlotWidget DEBUG]: Slot cleared by user.");
                    syncWithServer();
                }

                return true; // Mark the event as handled for this widget
            }
        }

        return false; // Pass the event to other components
    }





    private void syncWithServer() {
        if (onPress != null) {
            onPress.onPress(this); // Trigger server-side sync
        }
    }

    public boolean isMouseOver(double mouseX, double mouseY) {
        return mouseX >= getX() && mouseX <= (getX() + this.width) &&
                mouseY >= getY() && mouseY <= (getY() + this.height);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        narrationElementOutput.add(NarratedElementType.TITLE, Component.literal("Fake Slot Widget"));
    }

    @FunctionalInterface
    public interface PressAction {
        void onPress(FakeSlotWidget button);
    }

    private void logDebug(String message) {
        System.out.println("[FakeSlotWidget DEBUG]: " + message);
    }
}
