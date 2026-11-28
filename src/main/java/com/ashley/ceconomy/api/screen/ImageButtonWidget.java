package com.ashley.ceconomy.api.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public class ImageButtonWidget extends Button {

    private final ResourceLocation texture;
    private int uDefault, vDefault;
    private int uHovered, vHovered;
    private int uClicked, vClicked;
    private int uHoveredClicked, vHoveredClicked;
    private final int width, height;

    private boolean isToggled; // Tracks if the button is in the toggled state

    public ImageButtonWidget(OnPress onPress, int x, int y, int width, int height,
                             int uDefault, int vDefault,
                             int uHovered, int vHovered,
                             int uClicked, int vClicked,
                             int uHoveredClicked, int vHoveredClicked,
                             ResourceLocation texture) {
        super(x, y, width, height, Component.empty(), onPress, Button.DEFAULT_NARRATION);
        this.texture = texture;

        this.uDefault = uDefault;
        this.vDefault = vDefault;

        this.uHovered = uHovered;
        this.vHovered = vHovered;

        this.uClicked = uClicked;
        this.vClicked = vClicked;

        this.uHoveredClicked = uHoveredClicked;
        this.vHoveredClicked = vHoveredClicked;

        this.width = width;
        this.height = height;

        this.isToggled = false; // Default to untoggled
    }

    @Override
    public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
        Minecraft minecraft = Minecraft.getInstance();
        guiGraphics.setColor(1.0F, 1.0F, 1.0F, this.alpha);

        RenderSystem.enableBlend();
        RenderSystem.enableDepthTest();

        int u = uDefault, v = vDefault; // Default state

        if (isHovered) { // Only apply hovered textures if the button is hovered
            if (isToggled) {
                u = uHoveredClicked; // Hovered B
                v = vHoveredClicked;
            } else {
                u = uHovered; // Hovered S
                v = vHovered;
            }
        } else if (isToggled) {
            u = uClicked; // Default B (non-hovered)
            v = vClicked;
        }

        guiGraphics.blit(texture, getX(), getY(), u, v, width, height);

        RenderSystem.disableBlend();
    }




    @Override
    public void onPress() {
        this.isToggled = !this.isToggled; // Toggle the state
        super.onPress();
    }



    public boolean isToggled() {
        return isToggled;
    }

    public void setToggled(boolean toggled) {
        this.isToggled = toggled;
    }

    public void setHovered(boolean hovered) {
        this.isHovered = hovered;
    }

    /**
     * Updates the texture coordinates dynamically for all states.
     */
    public void setStateTextures(int uDefault, int vDefault,
                                 int uHovered, int vHovered,
                                 int uClicked, int vClicked,
                                 int uHoveredClicked, int vHoveredClicked) {
        this.uDefault = uDefault;
        this.vDefault = vDefault;

        this.uHovered = uHovered;
        this.vHovered = vHovered;

        this.uClicked = uClicked;
        this.vClicked = vClicked;

        this.uHoveredClicked = uHoveredClicked;
        this.vHoveredClicked = vHoveredClicked;
    }
}

