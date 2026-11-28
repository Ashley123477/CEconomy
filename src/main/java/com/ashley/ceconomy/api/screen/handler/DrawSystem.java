package com.ashley.ceconomy.api.screen.handler;

import com.ashley.ceconomy.api.screen.ScreenRect;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

public class DrawSystem {

    private final Font fontRenderer;
    private final int screenX;
    private final int screenY;

    public DrawSystem(Font fontRenderer, int screenX, int screenY) {
        this.fontRenderer = fontRenderer;
        this.screenX = screenX;
        this.screenY = screenY;
    }

    public void drawItemWithTooltip(ItemStack stack, int x, int y, int mouseX, int mouseY, GuiGraphics guiGraphics) {
        // Draw the item at the specified coordinates
        guiGraphics.renderItem(stack, x, y);

        // Render tooltip if mouse is over the item
        if (!stack.isEmpty() && new ScreenRect(x, y, 16, 16).contains(mouseX, mouseY)) {
            guiGraphics.renderTooltip(this.fontRenderer, stack, mouseX, mouseY);
        }
    }

    public void drawHoveringTooltip(Component text, boolean shadow, ScreenRect hoverBounds, int mouseX, int mouseY, GuiGraphics guiGraphics) {
        if (hoverBounds.contains(mouseX, mouseY)) {
            drawTooltip(new Component[]{text}, shadow, false, mouseX + 8, mouseY - 13, guiGraphics);
        }
    }

    public void drawTooltip(Component[] text, boolean shadow, boolean centeredString, int x, int y, GuiGraphics guiGraphics) {
        int maxLength = 0;

        // Calculate maximum line width
        for (Component line : text) {
            maxLength = Math.max(maxLength, this.fontRenderer.width(line));
        }

        // Tooltip dimensions and position
        int boxX = x + (centeredString ? -maxLength / 2 : 0);
        int boxY = y;
        int boxWidth = maxLength + 8; // Padding
        int boxHeight = text.length * this.fontRenderer.lineHeight + 4; // Padding

        // Render tooltip background
        guiGraphics.fill(boxX, boxY, boxX + boxWidth, boxY + boxHeight, 0xF0100010);

        // Render tooltip text
        for (int i = 0; i < text.length; i++) {
            guiGraphics.drawString(this.fontRenderer, text[i], boxX + 4, boxY + i * this.fontRenderer.lineHeight + 2, 0xFFFFFF, shadow);
        }
    }

    public void drawCenteredText(MutableComponent text, boolean shadow, int x, int y, GuiGraphics guiGraphics) {
        guiGraphics.drawString(this.fontRenderer, text.setStyle(Style.EMPTY.withColor(0x404040)), x - this.fontRenderer.width(text) / 2, y, 0xFFFFFF, shadow);
    }

    public Font getFontRenderer() {
        return this.fontRenderer;
    }

    public int getScreenX() {
        return screenX;
    }

    public int getScreenY() {
        return screenY;
    }
}
