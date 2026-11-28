package com.ashley.ceconomy.api.render;

import com.mojang.blaze3d.vertex.PoseStack;  // NeoForge equivalent of MatrixStack
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;  // NeoForge equivalent of VertexConsumerProvider
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.block.model.ItemTransforms;  // Equivalent for ModelTransformationMode
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;  // NeoForge equivalent of LightType
import net.minecraft.client.renderer.LightTexture;  // NeoForge equivalent of LightmapTextureManager

public class RenderedItemStack {

    private ItemStack stack;

    public RenderedItemStack() {
        this.stack = ItemStack.EMPTY;
    }

    public ItemStack getStack() {
        return this.stack;
    }

    public void setStack(ItemStack stack) {
        this.stack = stack;
    }

    public void render(PoseStack poseStack, MultiBufferSource bufferSource, Level world, BlockPos lightPos, int light, int overlay) {
        if (!this.stack.isEmpty()) {
            ItemRenderer itemRenderer = Minecraft.getInstance().getItemRenderer();
            itemRenderer.renderStatic(
                    stack,
                    ItemDisplayContext.GROUND,  // NeoForge equivalent for ModelTransformationMode.GROUND
                    light,
                    OverlayTexture.NO_OVERLAY,
                    poseStack,
                    bufferSource,
                    world,
                    0
            );
        }
    }

    private int getLightLevel(Level level, BlockPos pos) {
        int blockLight = level.getBrightness(LightLayer.BLOCK, pos);  // NeoForge equivalent of getLightLevel
        int skyLight = level.getBrightness(LightLayer.SKY, pos);
        return LightTexture.pack(blockLight, skyLight);  // NeoForge equivalent of LightmapTextureManager.pack
    }
}
