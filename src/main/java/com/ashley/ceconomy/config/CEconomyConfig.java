package com.ashley.ceconomy.config;

import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.bus.api.SubscribeEvent;

public class CEconomyConfig {

    public static final ModConfigSpec CLIENT_SPEC;
    public static final ModConfigSpec COMMON_SPEC;

    public static final CEconomyClientConfig CLIENT;
    public static final CEconomyCommonConfig COMMON;

    static {
        // Build client and common configs
        ModConfigSpec.Builder clientBuilder = new ModConfigSpec.Builder();
        ModConfigSpec.Builder commonBuilder = new ModConfigSpec.Builder();

        CLIENT = new CEconomyClientConfig(clientBuilder);
        CLIENT_SPEC = clientBuilder.build();

        COMMON = new CEconomyCommonConfig(commonBuilder);
        COMMON_SPEC = commonBuilder.build();
    }

    // Add back event handling methods to avoid the IllegalArgumentException
    @SubscribeEvent
    public static void onConfigLoad(final ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() == CLIENT_SPEC) {
            // Handle client config load logic here
        } else if (event.getConfig().getSpec() == COMMON_SPEC) {
            // Handle common config load logic here
        }
    }

    @SubscribeEvent
    public static void onConfigReload(final ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == CLIENT_SPEC) {
            // Handle client config reload logic here
        } else if (event.getConfig().getSpec() == COMMON_SPEC) {
            // Handle common config reload logic here
        }
    }
}
