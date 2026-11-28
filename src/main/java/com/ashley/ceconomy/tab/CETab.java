package com.ashley.ceconomy.tab;

import com.ashley.ceconomy.main.CEconomyMain;
import com.ashley.ceconomy.main.CEconomyRef;
import com.ashley.ceconomy.registry.BlockRegistry;
import com.ashley.ceconomy.registry.ItemRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class CETab {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(BuiltInRegistries.CREATIVE_MODE_TAB.key(), CEconomyRef.MOD_ID);


    public static final Supplier<CreativeModeTab> TAB_MAIN = CREATIVE_TABS.register("tab_main", () -> CreativeModeTab.builder()
            .icon(() -> new ItemStack(ItemRegistry.GOLD_COIN.get())) // Tab icon
            .title(Component.translatable("itemGroup.ceconomy.tabMain")) // Tab title
            .displayItems((parameters, output) -> {
                // Add all items
                ItemRegistry.ITEMS.getEntries().forEach(item -> {
                    try {
                        if (!shouldExclude(item.getId().toString())) {
                            ItemStack stack = new ItemStack(item.get(), 1);
                            output.accept(stack);
                        }
                    } catch (Exception e) {
                        CEconomyMain.LOGGER.error("Failed to add item to creative tab: " + item.getId(), e);
                    }
                });

                // Add the FULL_WALLET to the creative tab
                try {
                    ItemStack fullWallet = ItemRegistry.getFullWallet();
                    output.accept(fullWallet);
                } catch (Exception e) {
                    CEconomyMain.LOGGER.error("Failed to add FULL_WALLET to creative tab", e);
                }

                // Add all blocks
                BlockRegistry.BLOCKS.getEntries().forEach(block -> {
                    try {
                        if (!shouldExclude(block.getId().toString()) && block.get().asItem() != null) {
                            ItemStack stack = new ItemStack(block.get().asItem(), 1);
                            output.accept(stack);
                        }
                    } catch (Exception e) {
                        CEconomyMain.LOGGER.error("Failed to add block to creative tab: " + block.getId(), e);
                    }
                });
            })
            .build()
    );
    /**
     * Determines whether an item or block should be excluded from the creative tab.
     *
     * @param id The registry ID of the item or block.
     * @return True if the item/block should be excluded; false otherwise.
     */
    private static boolean shouldExclude(String id) {
        return id.equals("ceconomy:copper_coin_stack") ||
                id.equals("ceconomy:silver_coin_stack") ||
                id.equals("ceconomy:gold_coin_stack") ||
                id.equals("ceconomy:platinum_coin_stack") ||
                id.equals("ceconomy:diamond_coin_stack") ||
                id.equals("ceconomy:netherite_coin_stack");
    }
}
