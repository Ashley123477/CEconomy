package com.ashley.ceconomy.api.screen.handler;

import com.ashley.ceconomy.api.screen.ScreenErrorSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public abstract class BaseScreen<T extends BaseScreenHandler> extends AbstractContainerScreen<T> {

    protected DrawSystem drawSystem;
    protected ScreenErrorSystem errorSystem;

    public BaseScreen(T handler, Inventory inventory, Component title) {
        super(handler, inventory, title);
    }

    public abstract ResourceLocation getTexture();

    @Override
    protected void init() {
        super.init();
        drawSystem = new DrawSystem(font, leftPos, topPos);
        errorSystem = new ScreenErrorSystem(leftPos + (imageWidth / 2), topPos - 15);
    }

    @Override
    protected void containerTick() {
        super.containerTick(); // Call the parent class's tick logic
        if (errorSystem != null) {
            errorSystem.tick(); // Tick the error system only once per game tick
        }
    }


    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTicks, int mouseX, int mouseY) {
        guiGraphics.blit(getTexture(), leftPos, topPos, 0, 0, this.imageWidth, this.imageHeight);
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        super.renderLabels(guiGraphics, mouseX, mouseY);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(guiGraphics, mouseX, mouseY, partialTicks);
        super.render(guiGraphics, mouseX, mouseY, partialTicks);
        this.renderTooltip(guiGraphics, mouseX, mouseY);
    }

    public int getScreenX() {
        return leftPos;
    }

    public int getScreenY() {
        return topPos;
    }

    public Minecraft getMinecraft() {
        return Minecraft.getInstance();
    }
}
