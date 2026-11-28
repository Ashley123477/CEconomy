package com.ashley.ceconomy.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.function.Supplier;

public class CustomButton extends AbstractWidget {

    private final ResourceLocation texture;
    private final int textureX;
    private final int textureYDefault;
    private final int textureYHover;
    private final int textureWidth;
    private final int textureHeight;
    private final Runnable onPress;
    private final Supplier<List<Component>> tooltipSupplier; // Dynamic tooltip text
    private final SoundManager soundManager; // Add a SoundManager field

    public CustomButton(
            int x, int y, int width, int height,
            ResourceLocation texture,
            int textureX, int textureYDefault, int textureYHover,
            int textureWidth, int textureHeight,
            Runnable onPress, Supplier<List<Component>> tooltipSupplier, Font font, SoundManager soundManager
    ) {
        super(x, y, width, height, Component.empty());
        this.texture = texture;
        this.textureX = textureX;
        this.textureYDefault = textureYDefault;
        this.textureYHover = textureYHover;
        this.textureWidth = textureWidth;
        this.textureHeight = textureHeight;
        this.onPress = onPress;
        this.tooltipSupplier = tooltipSupplier;
        this.soundManager = soundManager; // Initialize SoundManager
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        boolean isHovered = this.isHoveredOrFocused();
        int textureY = isHovered ? textureYHover : textureYDefault;

        // Ensure rendering pipeline is clean
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();

        // Render the button texture
        graphics.blit(texture, this.getX(), this.getY(), textureX, textureY, textureWidth, textureHeight);

        // Restore render states
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }

    /** Evaluate every final screen pass, including while disabled, without focus-only hover. */
    public List<Component> getTooltipAt(int mouseX, int mouseY) {
        if (!visible || tooltipSupplier == null
                || !ScreenTooltips.contains(mouseX, mouseY, getX(), getY(), width, height)) return List.of();
        return tooltipSupplier.get();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.clicked(mouseX, mouseY)) {
            this.onPress.run(); // Trigger the action
            this.playDownSound(soundManager); // Use the provided SoundManager
            return true;
        }
        return false;
    }

    @Override
    public void onRelease(double mouseX, double mouseY) {
        // Reset the hover state when the mouse is released
        this.setFocused(false);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        narrationElementOutput.add(NarratedElementType.HINT, Component.translatable("button.ceconomy.custom"));
    }
}
