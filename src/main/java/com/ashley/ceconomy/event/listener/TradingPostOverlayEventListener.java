package com.ashley.ceconomy.event.listener;

import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.api.helper.InventoryHelper;
import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class TradingPostOverlayEventListener {

    private TradingPostOverlayEventListener() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(TradingPostOverlayEventListener::onRenderGui);
    }

    private static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || minecraft.screen != null) {
            return;
        }
        if (!(minecraft.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK
                || !(minecraft.level.getBlockEntity(hit.getBlockPos()) instanceof TradingPostBlockEntity tradingPost)
                || !tradingPost.isTradeValid()) {
            return;
        }

        ItemStack tradeStack = tradingPost.getTradeStack();
        MutableComponent action = Component.translatable(tradingPost.isBuyMode()
                ? "text.ceconomy.buying_capital"
                : "text.ceconomy.selling_capital");
        MutableComponent amount = Component.literal("x" + CurrencyHelper.insertCommasLong(
                tradingPost.getTradeAmount(),
                false
        )).withStyle(ChatFormatting.GOLD);
        MutableComponent tradeLine = action.append(" ")
                .append(amount)
                .append(" ")
                .append(tradeStack.getHoverName().copy());

        MutableComponent priceLine = Component.translatable("text.ceconomy.for_capital")
                .append(" ")
                .append(CurrencyHelper.formatCurrency(tradingPost.getTradePrice(), true)
                        .withStyle(ChatFormatting.GOLD));
        if (tradingPost.getMatchBinding() != null) priceLine = Component.translatable("text.ceconomy.request_quote");

        Component stockAmount = tradingPost.isAdminMode()
                ? Component.translatable("text.ceconomy.infinite").withStyle(ChatFormatting.GOLD)
                : Component.literal(CurrencyHelper.insertCommasLong(
                        InventoryHelper.countItems(tradingPost, tradeStack),
                        false
                )).withStyle(ChatFormatting.GOLD);
        MutableComponent stockLine = Component.translatable("text.ceconomy.stock")
                .append(": ")
                .append(stockAmount);

        GuiGraphics graphics = event.getGuiGraphics();
        int centerX = minecraft.getWindow().getGuiScaledWidth() / 2;
        int startY = minecraft.getWindow().getGuiScaledHeight() / 2 + 18;
        int contentWidth = Math.max(minecraft.font.width(tradeLine),
                Math.max(minecraft.font.width(priceLine), minecraft.font.width(stockLine)));
        int left = centerX - contentWidth / 2 - 5;
        int right = centerX + (contentWidth + 1) / 2 + 5;
        int top = startY - 4;
        int bottom = startY + 29;

        // Dark border and translucent inner panel keep the text readable over
        // bright blocks without obscuring more of the view than necessary.
        graphics.fill(left - 1, top - 1, right + 1, bottom + 1, 0xD0000000);
        graphics.fill(left, top, right, bottom, 0xB8202020);
        graphics.drawCenteredString(minecraft.font, tradeLine, centerX, startY, 0xFFFFFF);
        graphics.drawCenteredString(minecraft.font, priceLine, centerX, startY + 10, 0xFFFFFF);
        graphics.drawCenteredString(minecraft.font, stockLine, centerX, startY + 20, 0xFFFFFF);
    }
}
