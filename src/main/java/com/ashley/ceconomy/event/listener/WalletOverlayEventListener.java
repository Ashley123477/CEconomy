package com.ashley.ceconomy.event.listener;

import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.api.currency.inventory.ICurrencyInventoryItem;
import com.ashley.ceconomy.config.CEconomyConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.common.NeoForge;

public class WalletOverlayEventListener {

    public static void register() {
        NeoForge.EVENT_BUS.addListener(WalletOverlayEventListener::onRenderGui);
    }

    public static void onRenderGui(RenderGuiEvent.Post event) {
        // Ensure this is only executed on the client
        if (!isClientSide()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();

        // Ensure wallet overlay is enabled, no screens are open, and debug is off
        if (!CEconomyConfig.CLIENT.walletOverlay.get() || mc.showOnlyReducedInfo() || mc.player == null) {
            return;
        }

        GuiGraphics guiGraphics = event.getGuiGraphics();  // Use the event's GuiGraphics
        ItemStack stack = CurrencyHelper.getCurrentWallet(mc.player);

        if (stack.isEmpty() || !(stack.getItem() instanceof ICurrencyInventoryItem currencyItem)) {
            return; // Exit if no wallet is equipped or it's not a valid wallet
        }

        long currency = currencyItem.getCurrencyInventory(stack).getCurrency();
        Component currencyText = CurrencyHelper.formatCurrency(currency, true);

        int x = 5;
        int y = 3;
        int textOffsetX = 20;
        int textOffsetY = 4;

        // Position based on overlay corner configuration
        switch (CEconomyConfig.CLIENT.walletOverlayCorner.get()) {
            case TOP_RIGHT -> {
                x = mc.getWindow().getGuiScaledWidth() - 23;
                textOffsetX = -mc.font.width(currencyText) - 3;
            }
            case BOTTOM_RIGHT -> {
                x = mc.getWindow().getGuiScaledWidth() - 23;
                y = mc.getWindow().getGuiScaledHeight() - 20;
                textOffsetX = -mc.font.width(currencyText) - 3;
            }
            case BOTTOM_LEFT -> {
                y = mc.getWindow().getGuiScaledHeight() - 20;
            }
            // TOP_LEFT remains default
        }

        // Render the wallet icon and currency
        guiGraphics.renderItem(stack, x, y);
        Font font = mc.font;
        guiGraphics.drawString(font, currencyText, x + textOffsetX, y + textOffsetY, 0xFFFFFF, false);
    }

    /**
     * Utility method to check if the current context is client-side.
     */
    private static boolean isClientSide() {
        return FMLEnvironment.dist == Dist.CLIENT;
    }
}
