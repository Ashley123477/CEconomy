package com.ashley.ceconomy.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public class CEconomyCommonConfig {

    public final ModConfigSpec.BooleanValue tradeSheetEnabled;
    public final ModConfigSpec.BooleanValue tradeSheetAutoLoad;
    public final ModConfigSpec.BooleanValue tradeSheetApi;
    public final ModConfigSpec.ConfigValue<String> tradeSheetId;
    public final ModConfigSpec.ConfigValue<String> tradeSheetTab;
    public final ModConfigSpec.ConfigValue<String> tradeSheetCsvUrl;
    public final ModConfigSpec.ConfigValue<String> tradeSheetCredentialsFile;

    public final ModConfigSpec.BooleanValue securitySystem;
    public final ModConfigSpec.BooleanValue teammateSecurityAccess;
    public final ModConfigSpec.BooleanValue allySecurityAccess;

    public final ModConfigSpec.IntValue maxCurrencyNetworkSize;

    public final ModConfigSpec.LongValue walletCurrencyCapacity;
    public final ModConfigSpec.LongValue checkCurrencyCapacity;
    public final ModConfigSpec.LongValue bankCurrencyCapacity;
    public final ModConfigSpec.LongValue enderBankCurrencyCapacity;

    public final ModConfigSpec.IntValue tradingPostBroadcastDelayTicks;
    public final ModConfigSpec.BooleanValue tradingPostBroadcast;

    public final ModConfigSpec.IntValue cheapMoneyBagMinAmount;
    public final ModConfigSpec.IntValue cheapMoneyBagMaxAmount;

    public final ModConfigSpec.IntValue richMoneyBagMinAmount;
    public final ModConfigSpec.IntValue richMoneyBagMaxAmount;

    public CEconomyCommonConfig(ModConfigSpec.Builder builder) {
        builder.comment("Common settings").push("common");

        tradeSheetEnabled = builder.comment("Use Google Sheets for /ceconomy trades reload; false reloads local Trades.json.")
                .define("tradeSheetEnabled", false);
        tradeSheetAutoLoad = builder.comment("Fetch the sheet after loading local/cache definitions at server startup.")
                .define("tradeSheetAutoLoad", false);
        tradeSheetApi = builder.comment("Use Google Sheets API with a service-account file or CECONOMY_GOOGLE_ACCESS_TOKEN instead of public CSV.")
                .define("tradeSheetApi", false);
        tradeSheetId = builder.comment("Your spreadsheet ID; required for Google export/API mode.")
                .define("tradeSheetId", "");
        tradeSheetTab = builder.define("tradeSheetTab", "");
        tradeSheetCsvUrl = builder.comment("Optional HTTPS CSV source URL; blank uses the configured Google spreadsheet export.")
                .define("tradeSheetCsvUrl", "");
        tradeSheetCredentialsFile = builder.comment("Service-account JSON file for API mode; relative paths use the server working directory. Blank uses CECONOMY_GOOGLE_ACCESS_TOKEN. Never put JSON/key contents here.")
                .define("tradeSheetCredentialsFile", "");

        securitySystem = builder.comment("Enable or disable the security system.")
                .define("securitySystem", true);

        teammateSecurityAccess = builder.comment("Allow teammates to access secured items.")
                .define("teammateSecurityAccess", true);

        allySecurityAccess = builder.comment("Allow allies to access secured items.")
                .define("allySecurityAccess", true);

        maxCurrencyNetworkSize = builder.comment("Maximum size of the currency network.")
                .defineInRange("maxCurrencyNetworkSize", 2048, 1, Integer.MAX_VALUE);

        walletCurrencyCapacity = builder.comment("Maximum wallet currency capacity.")
                .defineInRange("walletCurrencyCapacity", 9000000000000000L, 1L, Long.MAX_VALUE);

        checkCurrencyCapacity = builder.comment("Maximum check currency capacity.")
                .defineInRange("checkCurrencyCapacity", 9000000000000000L, 1L, Long.MAX_VALUE);

        bankCurrencyCapacity = builder.comment("Maximum bank currency capacity.")
                .defineInRange("bankCurrencyCapacity", 9000000000000000L, 1L, Long.MAX_VALUE);

        enderBankCurrencyCapacity = builder.comment("Maximum ender bank currency capacity.")
                .defineInRange("enderBankCurrencyCapacity", 9000000000000000L, 1L, Long.MAX_VALUE);

        tradingPostBroadcastDelayTicks = builder.comment("Delay for trading post broadcasts in ticks.")
                .defineInRange("tradingPostBroadcastDelayTicks", 200, 1, Integer.MAX_VALUE);

        tradingPostBroadcast = builder.comment("Enable or disable trading post broadcasts.")
                .define("tradingPostBroadcast", true);

        cheapMoneyBagMinAmount = builder.comment("Minimum amount for a cheap money bag.")
                .defineInRange("cheapMoneyBagMinAmount", 10, 1, Integer.MAX_VALUE);

        cheapMoneyBagMaxAmount = builder.comment("Maximum amount for a cheap money bag.")
                .defineInRange("cheapMoneyBagMaxAmount", 100, 1, Integer.MAX_VALUE);

        richMoneyBagMinAmount = builder.comment("Minimum amount for a rich money bag.")
                .defineInRange("richMoneyBagMinAmount", 100, 1, Integer.MAX_VALUE);

        richMoneyBagMaxAmount = builder.comment("Maximum amount for a rich money bag.")
                .defineInRange("richMoneyBagMaxAmount", 300, 1, Integer.MAX_VALUE);

        builder.pop();
    }
}
