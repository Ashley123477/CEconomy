package com.ashley.ceconomy.api.screen;

import com.ashley.ceconomy.api.screen.handler.DrawSystem;
import com.ashley.ceconomy.main.CEconomyMain;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

public class ScreenErrorSystem {

    private final int x;
    private final int y;

    private float showTicks;

    private Component currentText;

    public ScreenErrorSystem(int x, int y) {
        this.x = x;
        this.y = y;
        this.currentText = Component.empty();
        if (CEconomyMain.isDebugMode()) {
            System.out.println("ScreenErrorSystem created at position (" + x + ", " + y + ")");
        }
    }

    public void showError(Component text) {
        showError(text, 3);
    }

    public void showError(Component text, float seconds) {
        if (CEconomyMain.isDebugMode()) {
            System.out.println("showError called with message: " + text.getString());
        }
        if (!hasError() || !currentText.equals(text)) {
            this.currentText = text;
            this.showTicks = seconds * 20; // Correctly calculate ticks for Minecraft
            if (CEconomyMain.isDebugMode()) {
                System.out.println("Error updated: " + text.getString() + " for " + seconds + " seconds.");
            }
        } else {
            if (CEconomyMain.isDebugMode()) {
                System.out.println("Error already active with the same message: " + text.getString());
            }
        }
    }


    public void tick() {
        if (showTicks > 0) {
            showTicks--;
            if (CEconomyMain.isDebugMode()) {
                System.out.println("Tick decremented. Remaining ticks: " + showTicks);
            }
        }

        // Ensure the message is cleared when ticks reach 0
        if (showTicks <= 0 && !currentText.equals(Component.empty())) {
            if (CEconomyMain.isDebugMode()) {
                System.out.println("Error cleared.");
            }
            currentText = Component.empty();
        }
    }







    public boolean hasError() {
        return showTicks > 0;
    }

    public Component getCurrentError() {
        return currentText;
    }

    public void render(GuiGraphics guiGraphics, DrawSystem drawSystem) {
        if (hasError()) {
            drawSystem.drawCenteredText(
                    currentText.copy().setStyle(Style.EMPTY.withColor(0xFF0000)), // Red error text
                    false,
                    x,
                    y,
                    guiGraphics
            );
        }
    }
}
