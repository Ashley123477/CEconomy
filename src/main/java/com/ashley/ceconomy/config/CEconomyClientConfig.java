package com.ashley.ceconomy.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public class CEconomyClientConfig {

    public final ModConfigSpec.BooleanValue walletOverlay;
    public final ModConfigSpec.EnumValue<WalletOverlayCorner> walletOverlayCorner;

    public CEconomyClientConfig(ModConfigSpec.Builder builder) {
        builder.comment("Client settings").push("client");

        walletOverlay = builder
                .comment("Enable or disable the wallet overlay.")
                .define("walletOverlay", true);

        walletOverlayCorner = builder
                .comment("Set the corner for the wallet overlay.")
                .defineEnum("walletOverlayCorner", WalletOverlayCorner.TOP_LEFT);

        builder.pop();
    }

    public enum WalletOverlayCorner {
        TOP_LEFT,
        TOP_RIGHT,
        BOTTOM_LEFT,
        BOTTOM_RIGHT
    }
}
