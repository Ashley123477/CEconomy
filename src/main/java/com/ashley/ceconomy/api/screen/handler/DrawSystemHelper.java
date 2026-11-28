package com.ashley.ceconomy.api.screen.handler;

import com.ashley.ceconomy.api.screen.ScreenRect;
import com.ashley.ceconomy.api.currency.CurrencyHelper;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public class DrawSystemHelper {

    /**
     * Draws a centered currency text and a tooltip for detailed currency info.
     *
     * @param currency        The current currency amount.
     * @param capacityCurrency The capacity of the currency (optional, can be ignored).
     * @param x               X position to center the text.
     * @param y               Y position to draw the text.
     * @param mouseX          X position of the mouse (for tooltip detection).
     * @param mouseY          Y position of the mouse (for tooltip detection).
     * @param drawSystem      The draw system used to render the text and tooltip.
     * @param guiGraphics     The rendering context for the GUI.
     */
    public static void drawCenteredCurrencyText(long currency, long capacityCurrency, int x, int y, int mouseX, int mouseY, DrawSystem drawSystem, GuiGraphics guiGraphics) {
        // Format the currency text
        MutableComponent text = CurrencyHelper.formatCurrency(currency, false);
        int textWidth = drawSystem.getFontRenderer().width(text);

        // Draw the centered text
        drawSystem.drawCenteredText(text, false, x, y, guiGraphics);

        // Format the tooltip text
        Component tooltipText = CurrencyHelper.formatCurrency(currency, true)
                .withStyle(style -> style.withColor(0xFFD700)); // Gold color (hex: D7)

        // Determine the screen rectangle for the tooltip detection
        ScreenRect rect = new ScreenRect(x - (textWidth / 2), y, textWidth, 8);

        // Draw the tooltip if the mouse is hovering over the rectangle
        if (rect.contains(mouseX, mouseY)) {
            guiGraphics.renderTooltip(
                    drawSystem.getFontRenderer(), // Font instance
                    tooltipText, // Tooltip text
                    mouseX, mouseY // Mouse position
            );
        }
    }


}
