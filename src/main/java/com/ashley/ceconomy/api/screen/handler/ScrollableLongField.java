package com.ashley.ceconomy.api.screen.handler;

import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.main.CEconomyMain;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

public class ScrollableLongField {

    private long value;
    private final long minValue;
    private final long maxValue;
    private final long maxAmount; // New field for maximum currency
    private long step = 1;
    private final Runnable onChange;

    private final int x;
    private final int y;
    private final int width;
    private final int height;

    private Component tooltip = Component.empty();
    private long delta = 1;
    private List<FormattedCharSequence> cachedTooltip = List.of();
    private boolean shouldRenderTooltip = false;
    private boolean showCurrentValue;
    private final boolean showSuffix;

    public ScrollableLongField(long initialValue, long minValue, long maxValue, long maxAmount, int x, int y, int width, int height, Runnable onChange, boolean showSuffix) {
        this.value = initialValue;
        this.minValue = minValue;
        this.maxValue = maxValue;
        this.maxAmount = maxAmount;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.onChange = onChange;
        this.showCurrentValue = true;
        this.showSuffix = showSuffix;
    }

    public void render(GuiGraphics graphics, int mouseX, int mouseY) {
        renderValue(graphics);
        if (isHovered(mouseX, mouseY)) {
            graphics.renderTooltip(Minecraft.getInstance().font, getTooltip(), mouseX, mouseY);
        }
    }

    /** Draw without a tooltip; container screens render tooltips in their final pass. */
    public void renderValue(GuiGraphics graphics) {
        String formattedValue = showSuffix
                ? CurrencyHelper.formatCurrency(value, false).getString() // Includes "RC"
                : CurrencyHelper.insertCommasLong(value, false);

        int textX = x + (width - Minecraft.getInstance().font.width(formattedValue)) / 2;
        int textY = y + (height - 7) / 2;

        graphics.drawString(
                Minecraft.getInstance().font,
                formattedValue,
                textX,
                textY,
                0x404040,
                false
        );

    }


    public boolean isHovered(int mouseX, int mouseY) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    public void setValue(long newValue) {
        // Clamp the new value between minValue and maxValue
        this.value = Math.max(minValue, Math.min(maxValue, newValue));
        // Notify about the value change
        onChange.run();
    }

    public boolean shouldRenderTooltip() {
        return shouldRenderTooltip;
    }

    public List<FormattedCharSequence> getCachedTooltip() {
        return cachedTooltip;
    }

    public boolean mouseScrolled(double scrollDelta, boolean shiftPressed) {
        if (shiftPressed) {
            // Adjust the step size dynamically
            if (scrollDelta > 0 && step < maxAmount) {
                step *= 10; // Increase step
                step = Math.min(step, maxAmount); // Clamp to maxAmount
            } else if (scrollDelta < 0 && step > 1) {
                step /= 10; // Decrease step
            }

            if (CEconomyMain.isDebugMode()) {
                System.out.println("Step changed to: " + step); // Debug step change
            }
        } else {
            // Adjust the value by the current step size
            if (scrollDelta > 0) {
                // Increase value, but do not exceed maxValue
                value = Math.min(value + step, maxValue);
            } else if (scrollDelta < 0) {
                // Decrease value, but do not go below minValue
                value = Math.max(value - step, minValue);
            }
            if (CEconomyMain.isDebugMode()) {
                System.out.println("Value changed to: " + value); // Debug value change
            }
        }

        // Notify about the value change
        onChange.run();
        return true;
    }

    public void setShowCurrentValue(boolean showCurrentValue) {
        this.showCurrentValue = showCurrentValue;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public long getValue() {
        return value;
    }

    public long getDelta() {
        return delta;
    }

    public void setDelta(long delta) {
        this.delta = delta;
    }

    public void setText(Component text) {
        this.tooltip = text;
    }

    public void setTooltip(Component tooltip) {
        this.tooltip = tooltip;
    }

    public long getStep() {
        return step;
    }

    // Tooltip method that adjusts the position to render the tooltip above
    public void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        List<FormattedCharSequence> tooltip = getTooltip();

        // Adjust the Y position of the tooltip to appear above the ScrollableLongField
        int tooltipX = mouseX;
        int tooltipY = y - tooltip.size() * 10; // Position the tooltip above the scrollable field

        // Render the tooltip using the correct method
        graphics.renderTooltip(Minecraft.getInstance().font, tooltip, tooltipX, tooltipY);
    }

    // Tooltip content
    public List<FormattedCharSequence> getTooltip() {
        Component formattedStep = showSuffix ? CurrencyHelper.formatCurrency(step, true)
                : Component.literal(CurrencyHelper.insertCommasLong(step, false));
        boolean shift = Screen.hasShiftDown();
        var lines = new java.util.ArrayList<FormattedCharSequence>();
        lines.add(Component.translatable(shift ? "screen.scroll.adjust_step" : "screen.scroll.adjust_value",
                formattedStep).getVisualOrderText());
        lines.add(Component.translatable(shift ? "screen.scroll.step" : "screen.scroll.shift_hint",
                formattedStep).withStyle(ChatFormatting.GRAY).getVisualOrderText());
        if (showCurrentValue) {
            Component formattedValue = showSuffix ? CurrencyHelper.formatCurrency(value, true)
                    : Component.literal(CurrencyHelper.insertCommasLong(value, false));
            lines.add(Component.translatable("screen.scroll.current_value", formattedValue)
                    .withStyle(ChatFormatting.GOLD).getVisualOrderText());
        }
        return lines;
    }
}
