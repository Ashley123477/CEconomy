package com.ashley.ceconomy.event.listener;

import com.ashley.ceconomy.registry.BlockRegistry;
import com.ashley.ceconomy.registry.ItemRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.List;

/** Client-only replacement for the expandable CCore lore used by the 1.18 mod. */
public final class ItemHelpTooltipEventListener {

    private ItemHelpTooltipEventListener() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ItemHelpTooltipEventListener::onItemTooltip);
    }

    private static void onItemTooltip(ItemTooltipEvent event) {
        HelpContent help = getHelp(event.getItemStack().getItem());
        if (help == null) {
            return;
        }

        List<Component> tooltip = event.getToolTip();
        tooltip.add(Component.empty());

        if (Screen.hasShiftDown()) {
            tooltip.add(sectionHeading("lore.ceconomy.key.shift", "lore.ceconomy.info"));
            tooltip.add(Component.translatable(help.informationKey()).withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(collapsedPrompt("lore.ceconomy.key.shift", "lore.ceconomy.info"));
        }

        if (!help.controls().isEmpty()) {
            if (Screen.hasControlDown()) {
                tooltip.add(sectionHeading("lore.ceconomy.key.ctrl", "lore.ceconomy.controls"));
                for (Control control : help.controls()) {
                    tooltip.add(controlLine(control.typeKey(), control.descriptionKey()));
                }
            } else {
                tooltip.add(collapsedPrompt("lore.ceconomy.key.ctrl", "lore.ceconomy.controls"));
            }
        }
    }

    private static HelpContent getHelp(Item item) {
        if (item == BlockRegistry.BANK_ITEM.get()) {
            return help("lore.ceconomy.bank", use("lore.ceconomy.bank.use"));
        }
        if (item == BlockRegistry.ENDER_BANK.get().asItem()) {
            return help("lore.ceconomy.ender_bank", use("lore.ceconomy.ender_bank.use"));
        }
        if (item == BlockRegistry.TRADING_POST.get().asItem()) {
            return help("lore.ceconomy.trading_post",
                    use("lore.ceconomy.trading_post.use"),
                    control("lore.ceconomy.control_type.sneak_use", "lore.ceconomy.trading_post.sneak_use"));
        }
        if (item == BlockRegistry.CURRENCY_NETWORK_CABLE.get().asItem()
                || item == BlockRegistry.CURRENCY_NETWORK_CABLE_BLOCK.get().asItem()) {
            return help("lore.ceconomy.currency_network_cable");
        }
        if (item == BlockRegistry.CURRENCY_NETWORK_GATE.get().asItem()) {
            return help("lore.ceconomy.currency_network_gate");
        }
        if (item == BlockRegistry.RARITANIUM_ORE.get().asItem()
                || item == BlockRegistry.DEEPSLATE_RARITANIUM_ORE.get().asItem()) {
            return help("lore.ceconomy.raritanium_ore");
        }
        if (item == ItemRegistry.WALLET.get()) {
            return help("lore.ceconomy.wallet", use("lore.ceconomy.wallet.use"));
        }
        if (item == ItemRegistry.CHECK.get()) {
            return help("lore.ceconomy.check", use("lore.ceconomy.check.use"));
        }
        if (item == ItemRegistry.CHEAP_MONEY_BAG.get() || item == ItemRegistry.RICH_MONEY_BAG.get()) {
            return help("lore.ceconomy.money_bag", use("lore.ceconomy.money_bag.use"));
        }
        return null;
    }

    private static MutableComponent collapsedPrompt(String keyName, String sectionName) {
        return bracketedKey(keyName).append(" ")
                .append(Component.translatable(sectionName).withStyle(ChatFormatting.GRAY));
    }

    private static MutableComponent sectionHeading(String keyName, String sectionName) {
        return bracketedKey(keyName).append(" ")
                .append(Component.translatable(sectionName).withStyle(ChatFormatting.GOLD));
    }

    private static MutableComponent controlLine(String controlType, String description) {
        return bracketedKey(controlType).append(" ")
                .append(Component.translatable(description).withStyle(ChatFormatting.GRAY));
    }

    private static MutableComponent bracketedKey(String translationKey) {
        return Component.literal("[").withStyle(ChatFormatting.DARK_GRAY)
                .append(Component.translatable(translationKey).withStyle(ChatFormatting.YELLOW))
                .append(Component.literal("]").withStyle(ChatFormatting.DARK_GRAY));
    }

    private static HelpContent help(String informationKey, Control... controls) {
        return new HelpContent(informationKey, List.of(controls));
    }

    private static Control use(String descriptionKey) {
        return control("lore.ceconomy.control_type.use", descriptionKey);
    }

    private static Control control(String typeKey, String descriptionKey) {
        return new Control(typeKey, descriptionKey);
    }

    private record HelpContent(String informationKey, List<Control> controls) {
    }

    private record Control(String typeKey, String descriptionKey) {
    }
}
