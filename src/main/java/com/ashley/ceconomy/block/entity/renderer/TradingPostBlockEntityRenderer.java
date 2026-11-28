package com.ashley.ceconomy.block.entity.renderer;

import com.ashley.ceconomy.api.render.RenderedFloatingItemStack;
import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.item.BlockItem;

public class TradingPostBlockEntityRenderer implements BlockEntityRenderer<TradingPostBlockEntity> {

    private final RenderedFloatingItemStack tradeStack = new RenderedFloatingItemStack();

    public TradingPostBlockEntityRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(TradingPostBlockEntity tradingPost, float partialTicks, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, int packedOverlay) {

        tradeStack.setStack(tradingPost.getTradeStack());

        if (!tradingPost.getTradeStack().isEmpty()) {

            // Update spinning and floating before rendering
            tradeStack.updateSpinningAndFloating();

            poseStack.pushPose();

            // Position the item above the block
            poseStack.translate(0.5F, 0.5F, 0.5F);

            // Apply rotation for spinning
            long gameTime = tradingPost.getLevel().getGameTime(); // Use game time for consistent spinning
            float rotationAngle = (gameTime % 360) * 2.5F; // Adjust speed as needed
            poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(rotationAngle));

            // Adjust for BlockItems
            if (tradingPost.getTradeStack().getItem() instanceof BlockItem) {
                poseStack.translate(0.0D, -0.1D, 0.0D);
            }

            // Render the item
            tradeStack.render(poseStack, bufferSource, tradingPost.getLevel(), tradingPost.getBlockPos(), packedLight, packedOverlay);
            poseStack.popPose();
        }
    }

}
