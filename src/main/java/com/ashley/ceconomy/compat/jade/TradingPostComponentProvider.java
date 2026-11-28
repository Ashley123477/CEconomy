package com.ashley.ceconomy.compat.jade;

import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.api.helper.InventoryHelper;
import com.ashley.ceconomy.block.entity.TradingPostBlockEntity;
import com.ashley.ceconomy.main.CEconomyRef;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.IElementHelper;

public enum TradingPostComponentProvider implements IBlockComponentProvider {

    INSTANCE;

    private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(
            CEconomyRef.MOD_ID,
            "trading_post"
    );

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        if (!(accessor.getBlockEntity() instanceof TradingPostBlockEntity tradingPost) || !tradingPost.isTradeValid()) {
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

        IElementHelper elements = IElementHelper.get();
        tooltip.add(action.append(" ").append(amount).append(" "));
        tooltip.append(elements.smallItem(tradeStack));
        tooltip.append(tradeStack.getHoverName());

        MutableComponent price = tradingPost.getMatchBinding() != null ? Component.translatable("text.ceconomy.request_quote")
                : CurrencyHelper.formatCurrency(tradingPost.getTradePrice(), true)
                .withStyle(ChatFormatting.GOLD);
        tooltip.add(tradingPost.getMatchBinding() != null ? price
                : Component.translatable("text.ceconomy.for_capital").append(" ").append(price));

        Component stockAmount = tradingPost.isAdminMode()
                ? Component.translatable("text.ceconomy.infinite").withStyle(ChatFormatting.GOLD)
                : Component.literal(CurrencyHelper.insertCommasLong(
                        InventoryHelper.countItems(tradingPost, tradeStack),
                        false
                )).withStyle(ChatFormatting.GOLD);
        tooltip.add(Component.translatable("text.ceconomy.stock")
                .append(": ")
                .append(stockAmount));
    }

    @Override
    public ResourceLocation getUid() {
        return UID;
    }
}
