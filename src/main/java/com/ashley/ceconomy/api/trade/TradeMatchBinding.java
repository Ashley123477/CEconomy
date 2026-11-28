package com.ashley.ceconomy.api.trade;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

public record TradeMatchBinding(ResourceLocation providerId, PartialPolicy policy, CompoundTag options) {
    public enum PartialPolicy { ALL_OR_NOTHING, ALLOW_PARTIAL }
    public TradeMatchBinding {
        java.util.Objects.requireNonNull(providerId);
        java.util.Objects.requireNonNull(policy);
        options = java.util.Objects.requireNonNull(options).copy();
    }
    @Override public CompoundTag options() { return options.copy(); }
    public CompoundTag save() {
        var tag = new CompoundTag();
        tag.putString("Provider", providerId.toString());
        tag.putString("Policy", policy.name());
        tag.put("Options", options.copy());
        return tag;
    }
    public static TradeMatchBinding load(CompoundTag tag) {
        return new TradeMatchBinding(ResourceLocation.parse(tag.getString("Provider")),
                PartialPolicy.valueOf(tag.getString("Policy")), tag.getCompound("Options"));
    }
}
