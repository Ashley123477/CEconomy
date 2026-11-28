package com.ashley.ceconomy.api.trade;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import java.util.List;
import java.util.UUID;

/** Pure server-thread quoting. All stacks/options are defensive snapshots. */
@FunctionalInterface
public interface TradeMatchProvider {
    Offer quote(Context context, List<Candidate> candidates, int requestedItems);
    /** Optional concise identity for selling tooltips; addons interpret their own components. */
    default String describe(Context context, ItemStack stack) { return stack.getHoverName().getString(); }
    record Context(UUID playerId, ResourceLocation dimension, BlockPos position, String fileKey,
                   ItemStack template, int itemsPerSet, long basePrice, boolean adminMode, CompoundTag options) {
        public Context { template = template.copy(); options = options.copy(); position = position.immutable(); }
        @Override public ItemStack template() { return template.copy(); }
        @Override public CompoundTag options() { return options.copy(); }
    }
    record Candidate(int slot, ItemStack stack) {
        public Candidate { stack = stack.copy(); }
        @Override public ItemStack stack() { return stack.copy(); }
    }
    record Selection(int slot, int count, long unitPrice) {}
    record Offer(List<Selection> selections, String label) {
        public Offer { selections = List.copyOf(selections); java.util.Objects.requireNonNull(label); }
    }
}
