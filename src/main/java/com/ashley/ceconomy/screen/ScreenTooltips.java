package com.ashley.ceconomy.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Vector2i;

import java.util.ArrayList;
import java.util.List;

/** Screen-coordinate tooltips, drawn only after container items and widgets. */
public final class ScreenTooltips {
    private ScreenTooltips() {}

    static final ClientTooltipPositioner POSITIONER = (width, height, mouseX, mouseY, tipWidth, tipHeight) -> {
        int x = mouseX + 12;
        if (x + tipWidth + 4 > width) x = mouseX - 12 - tipWidth;
        int y = mouseY - 12;
        return new Vector2i(
                Math.max(4, Math.min(x, width - tipWidth - 4)),
                Math.max(4, Math.min(y, height - tipHeight - 6)));
    };

    public static boolean contains(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    static void addInfo(List<Component> lines, boolean alt, Component... help) {
        if (alt) {
            for (Component line : help) lines.add(line.copy().withStyle(ChatFormatting.GRAY));
        } else {
            lines.add(Component.translatable("tooltip.ceconomy.hold_alt").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    public static void render(GuiGraphics graphics, Font font, List<Component> tooltip, int mouseX, int mouseY) {
        graphics.renderTooltip(font, wrap(font, tooltip, graphics.guiWidth()), POSITIONER, mouseX, mouseY);
    }

    static List<FormattedCharSequence> wrap(Font font, List<Component> tooltip, int screenWidth) {
        List<FormattedCharSequence> lines = new ArrayList<>();
        int wrapWidth = Math.max(1, Math.min(220, screenWidth - 12));
        for (Component line : tooltip) lines.addAll(font.split(line, wrapWidth));
        return lines;
    }
}
