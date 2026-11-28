package com.ashley.ceconomy.screen;

import com.ashley.ceconomy.api.item.ValuableItem;
import com.ashley.ceconomy.api.item.ValuableItemHelper;
import com.ashley.ceconomy.api.screen.handler.ScrollableLongField;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ScreenTooltipTest {
    @BeforeAll static void bootstrap() {
        com.ashley.ceconomy.trades.TestSupport.ensureBootstrapped();
    }

    @Test void walletModifiersAndCostMatchInNormalAndAltViews() {
        boolean[][] modifiers = {{false, false}, {false, true}, {true, false}, {true, true}};
        int[] expected = {1, 16, 64, 576};
        ValuableItem coin = new ValuableItem("minecraft:gold_nugget", 125, true);
        for (int i = 0; i < expected.length; i++) for (boolean alt : new boolean[]{false, true}) {
            int amount = WalletScreen.withdrawalAmount(modifiers[i][0], modifiers[i][1]);
            assertEquals(expected[i], amount);
            var lines = WalletScreen.withdrawalTooltip(new ItemStack(Items.GOLD_NUGGET), coin, amount, alt);
            assertEquals(2, lines.size());
            var action = (TranslatableContents) lines.getFirst().getContents();
            assertEquals("tooltip.ceconomy.wallet.withdraw", action.getKey());
            assertEquals(expected[i], action.getArgs()[0]);
            assertTrue(((Component) action.getArgs()[1]).getString().startsWith(
                    new java.text.DecimalFormat("#,###").format(125L * expected[i])));
            assertEquals(alt ? "tooltip.ceconomy.wallet.modifiers" : "tooltip.ceconomy.hold_alt",
                    ((TranslatableContents) lines.getLast().getContents()).getKey());
            assertNull(lines.getFirst().getStyle().getColor());
            assertEquals((alt ? net.minecraft.ChatFormatting.GRAY : net.minecraft.ChatFormatting.DARK_GRAY).getColor(),
                    lines.getLast().getStyle().getColor().getValue());
        }
    }

    @Test void hoveredButtonReevaluatesAltAndModifiersWithoutMouseMovement() {
        AtomicInteger amount = new AtomicInteger(1);
        var alt = new java.util.concurrent.atomic.AtomicBoolean(false);
        CustomButton button = new CustomButton(100, 60, 19, 18,
                ResourceLocation.fromNamespaceAndPath("ceconomy", "textures/gui/gui_textures.png"),
                0, 15, 34, 19, 18, () -> fail("Hover must not trigger a transaction"),
                () -> WalletScreen.withdrawalTooltip(new ItemStack(Items.GOLD_NUGGET),
                        new ValuableItem("minecraft:gold_nugget", 125, true), amount.get(), alt.get()), null, null);
        for (int value : new int[]{1, 16, 64, 576, 1}) for (boolean help : new boolean[]{false, true, false}) {
            amount.set(value);
            alt.set(help);
            var lines = button.getTooltipAt(105, 65);
            assertEquals(value, ((TranslatableContents) lines.getFirst().getContents()).getArgs()[0]);
            assertEquals(help ? "tooltip.ceconomy.wallet.modifiers" : "tooltip.ceconomy.hold_alt",
                    ((TranslatableContents) lines.getLast().getContents()).getKey());
        }
        button.active = false;
        assertFalse(button.getTooltipAt(105, 65).isEmpty());
        button.setFocused(true);
        assertTrue(button.getTooltipAt(99, 65).isEmpty());
        assertTrue(button.getTooltipAt(119, 65).isEmpty());
        assertTrue(button.getTooltipAt(105, 78).isEmpty());
        button.visible = false;
        assertTrue(button.getTooltipAt(105, 65).isEmpty());
    }

    @Test void emptyCatalogAndOverflowReasonsStayVisibleWithoutAlt() {
        ItemStack output = ValuableItemHelper.walletOutputStack(List.of(), 0);
        assertTrue(output.isEmpty());
        for (boolean alt : new boolean[]{false, true}) {
            for (var lines : List.of(WalletScreen.selectorTooltip(output, null, alt),
                    WalletScreen.withdrawalTooltip(output, null, 576, alt))) {
                assertEquals(3, lines.size());
                assertEquals("tooltip.ceconomy.wallet.empty",
                        ((TranslatableContents) lines.get(1).getContents()).getKey());
            }
            var lines = WalletScreen.withdrawalTooltip(new ItemStack(Items.GOLD_NUGGET),
                    new ValuableItem("minecraft:gold_nugget", Long.MAX_VALUE, true), 576, alt);
            assertEquals("tooltip.ceconomy.wallet.cost_overflow",
                    ((TranslatableContents) lines.get(1).getContents()).getKey());
        }
    }

    @Test void selectorKeepsNameAndValueInBothViews() {
        for (boolean alt : new boolean[]{false, true}) {
            var lines = WalletScreen.selectorTooltip(new ItemStack(Items.GOLD_NUGGET),
                    new ValuableItem("minecraft:gold_nugget", 125, true), alt);
            assertEquals(3, lines.size());
            assertEquals(new ItemStack(Items.GOLD_NUGGET).getHoverName().getString(), lines.getFirst().getString());
            assertTrue(lines.get(1).getString().startsWith("125"));
            assertEquals(alt ? "tooltip.ceconomy.wallet.scroll" : "tooltip.ceconomy.hold_alt",
                    ((TranslatableContents) lines.getLast().getContents()).getKey());
        }
    }

    @Test void bankTransfersKeepAmountAndMissingWalletReasonInBothViews() {
        for (boolean deposit : new boolean[]{false, true}) for (boolean wallet : new boolean[]{false, true}) {
            var normal = AbstractBankScreen.transferTooltip(deposit, 1234, wallet, false);
            var help = AbstractBankScreen.transferTooltip(deposit, 1234, wallet, true);
            assertEquals(normal.getFirst(), help.getFirst());
            var action = (TranslatableContents) normal.getFirst().getContents();
            assertEquals(deposit ? "tooltip.ceconomy.bank.deposit_amount" : "tooltip.ceconomy.bank.withdraw_amount",
                    action.getKey());
            assertTrue(((Component) action.getArgs()[0]).getString().startsWith("1,234"));
            assertEquals(wallet ? 2 : 3, normal.size());
            assertEquals(wallet ? 3 : 4, help.size());
            if (!wallet) {
                assertEquals(normal.get(1), help.get(1));
                assertEquals("tooltip.ceconomy.bank.no_wallet",
                        ((TranslatableContents) normal.get(1).getContents()).getKey());
            }
            assertEquals("tooltip.ceconomy.bank.adjust",
                    ((TranslatableContents) help.getLast().getContents()).getKey());
        }
    }

    @Test void bankAmountShowsCurrentStepWithAndWithoutAlt() {
        var normal = AbstractBankScreen.amountTooltip(1234, 100, false);
        var help = AbstractBankScreen.amountTooltip(1234, 100, true);
        assertEquals(3, normal.size());
        assertEquals(4, help.size());
        assertEquals(normal.getFirst(), help.getFirst());
        assertTrue(normal.getFirst().getString().startsWith("1,234"));
        assertEquals(normal.get(1), help.get(1));
        var step = (TranslatableContents) normal.get(1).getContents();
        assertEquals("tooltip.ceconomy.bank.step", step.getKey());
        assertTrue(((Component) step.getArgs()[0]).getString().startsWith("100"));
        assertEquals("tooltip.ceconomy.hold_alt", ((TranslatableContents) normal.getLast().getContents()).getKey());
        assertEquals("tooltip.ceconomy.bank.scroll", ((TranslatableContents) help.get(2).getContents()).getKey());
        assertEquals("tooltip.ceconomy.bank.shift_scroll", ((TranslatableContents) help.getLast().getContents()).getKey());
    }
    @Test void selectorScrollingWrapsBothWaysAndEmptyCatalogNeverDividesByZero() {
        assertEquals(1, WalletScreen.scrolledOutputIndex(0, 3, 1));
        assertEquals(0, WalletScreen.scrolledOutputIndex(2, 3, 1));
        assertEquals(2, WalletScreen.scrolledOutputIndex(0, 3, -1));
        assertEquals(0, WalletScreen.scrolledOutputIndex(0, 1, -1));
        assertEquals(2, WalletScreen.scrolledOutputIndex(2, 3, 0));
        for (double delta : new double[]{-1, 0, 1}) {
            assertEquals(0, WalletScreen.scrolledOutputIndex(0, 0, delta));
        }
    }

    @Test void translatedHelpWrapsWithoutLosingTextAndPreservesStyles() throws Exception {
        var json = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(java.nio.file.Path.of(
                "src/main/resources/assets/ceconomy/lang/en_us.json"))).getAsJsonObject();
        for (int glyphWidth : new int[]{6, 9}) {
            var fontSet = new net.minecraft.client.gui.font.FontSet(null, ResourceLocation.withDefaultNamespace("test")) {
                @Override public com.mojang.blaze3d.font.GlyphInfo getGlyphInfo(int character, boolean filter) {
                    return (com.mojang.blaze3d.font.GlyphInfo.SpaceGlyphInfo) () -> glyphWidth;
                }
            };
            var font = new net.minecraft.client.gui.Font(id -> fontSet, false);
            for (var entry : json.entrySet()) {
                if (!entry.getKey().startsWith("tooltip.ceconomy.")) continue;
                Component line = Component.translatableWithFallback(entry.getKey(), entry.getValue().getAsString(),
                        "9,999,999", Component.literal("Long Selected Coin Name"))
                        .withStyle(net.minecraft.ChatFormatting.GOLD);
                for (int screenWidth : new int[]{320, 427, 640, 1280}) {
                    var wrapped = ScreenTooltips.wrap(font, List.of(line), screenWidth);
                    StringBuilder text = new StringBuilder();
                    for (var sequence : wrapped) {
                        assertTrue(font.width(sequence) <= Math.min(220, screenWidth - 12));
                        sequence.accept((index, style, codePoint) -> {
                            assertEquals(net.minecraft.ChatFormatting.GOLD.getColor(), style.getColor().getValue());
                            text.appendCodePoint(codePoint);
                            return true;
                        });
                    }
                    assertEquals(line.getString().replaceAll("\\s", ""), text.toString().replaceAll("\\s", ""));
                }
            }
        }
    }

    @Test void inventoryStatusAndLongSaleErrorsFitTheirAvailableSpace() throws Exception {
        var json = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(java.nio.file.Path.of(
                "src/main/resources/assets/ceconomy/lang/en_us.json"))).getAsJsonObject();
        var fontSet = new net.minecraft.client.gui.font.FontSet(null, ResourceLocation.withDefaultNamespace("test")) {
            @Override public com.mojang.blaze3d.font.GlyphInfo getGlyphInfo(int character, boolean filter) {
                return (com.mojang.blaze3d.font.GlyphInfo.SpaceGlyphInfo) () -> 6;
            }
        };
        var font = new net.minecraft.client.gui.Font(id -> fontSet, false);
        for (String key : List.of("text.ceconomy.inventory_checking", "text.ceconomy.inventory_value_unavailable"))
            assertTrue(font.width(json.get(key).getAsString()) <= 72, "Status overlaps the Value label");
        var error = Component.literal(json.get("text.ceconomy.inventory_sale_unavailable").getAsString())
                .withStyle(net.minecraft.ChatFormatting.RED);
        for (int width : new int[]{320, 427, 640, 1280}) {
            var lines = ScreenTooltips.wrap(font, List.of(error), width);
            assertTrue(lines.size() > 1, "Long error was not wrapped");
            int tipWidth = lines.stream().mapToInt(font::width).max().orElseThrow();
            assertTrue(tipWidth <= 220);
            var position = ScreenTooltips.POSITIONER.positionTooltip(width, 240, width / 2, 10, tipWidth, lines.size() * 10 + 2);
            assertTrue(position.x() >= 4 && position.x() + tipWidth + 4 <= width);
            assertTrue(position.y() >= 4 && position.y() + lines.size() * 10 + 6 <= 240);
        }
    }
    @Test void bankScrollingChangesAmountOrStepAndRespectsLimits() {
        var field = new ScrollableLongField(1, 1, 1000, 1000, 58, 40, 60, 11, () -> {}, true);
        field.mouseScrolled(1, false);
        assertEquals(2, field.getValue());
        field.mouseScrolled(1, true);
        assertEquals(10, field.getStep());
        assertEquals(2, field.getValue());
        field.mouseScrolled(1, false);
        assertEquals(12, field.getValue());
        field.mouseScrolled(-1, true);
        assertEquals(1, field.getStep());
        field.mouseScrolled(-1, false);
        assertEquals(11, field.getValue());
        for (int i = 0; i < 6; i++) field.mouseScrolled(1, true);
        assertEquals(1000, field.getStep());
        assertEquals(11, field.getValue());
        field.mouseScrolled(1, false);
        assertEquals(1000, field.getValue());
        field.mouseScrolled(-1, false);
        assertEquals(1, field.getValue());
        field.mouseScrolled(0, true);
        assertEquals(1, field.getValue());
        assertEquals(1000, field.getStep());
        assertTrue(field.isHovered(58, 40));
        assertTrue(field.isHovered(117, 50));
        assertFalse(field.isHovered(118, 50));
        assertFalse(field.isHovered(117, 51));
    }

    @Test void completeNormalAndAltViewsFitScaledScreensWithUnavailableStates() throws Exception {
        var json = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(java.nio.file.Path.of(
                "src/main/resources/assets/ceconomy/lang/en_us.json"))).getAsJsonObject();
        var fontSet = new net.minecraft.client.gui.font.FontSet(null, ResourceLocation.withDefaultNamespace("test")) {
            @Override public com.mojang.blaze3d.font.GlyphInfo getGlyphInfo(int character, boolean filter) {
                return (com.mojang.blaze3d.font.GlyphInfo.SpaceGlyphInfo) () -> 6;
            }
        };
        var font = new net.minecraft.client.gui.Font(id -> fontSet, false);
        int[][] windows = {{640, 480}, {854, 480}, {1280, 720}, {1920, 1080}, {2560, 1440}};
        for (boolean alt : new boolean[]{false, true}) for (int amount : new int[]{1, 16, 64, 576}) {
            var views = List.of(
                    WalletScreen.withdrawalTooltip(new ItemStack(Items.GOLD_NUGGET),
                            new ValuableItem("minecraft:gold_nugget", 125, true), amount, alt),
                    WalletScreen.withdrawalTooltip(ItemStack.EMPTY, null, amount, alt),
                    WalletScreen.selectorTooltip(new ItemStack(Items.GOLD_NUGGET),
                            new ValuableItem("minecraft:gold_nugget", 125, true), alt),
                    WalletScreen.selectorTooltip(ItemStack.EMPTY, null, alt),
                    AbstractBankScreen.transferTooltip(true, amount, true, alt),
                    AbstractBankScreen.transferTooltip(false, amount, true, alt),
                    AbstractBankScreen.transferTooltip(true, amount, false, alt),
                    AbstractBankScreen.transferTooltip(false, amount, false, alt),
                    AbstractBankScreen.amountTooltip(amount, 100, alt));
            for (var view : views) {
                var translated = view.stream().map(line -> {
                    Component text = line;
                    if (line.getContents() instanceof TranslatableContents content && json.has(content.getKey())) {
                        text = Component.translatableWithFallback(content.getKey(),
                                json.get(content.getKey()).getAsString(), content.getArgs());
                    }
                    return (Component) Component.literal(text.getString().replace("text.ceconomy.currency_name",
                            json.get("text.ceconomy.currency_name").getAsString())).withStyle(line.getStyle());
                }).toList();
                for (int[] window : windows) for (int scale = 1; scale <= 6; scale++) {
                    int width = (window[0] + scale - 1) / scale;
                    int height = (window[1] + scale - 1) / scale;
                    if (width < 320 || height < 240) continue;
                    var wrapped = ScreenTooltips.wrap(font, translated, width);
                    assertTrue(wrapped.size() <= (alt ? 6 : 3), "Compact view exceeds its line budget");
                    int tipWidth = wrapped.stream().mapToInt(font::width).max().orElse(0);
                    int tipHeight = wrapped.size() * 10 + 2;
                    for (int x : new int[]{0, width / 2, width - 1}) for (int y : new int[]{0, height / 2, height - 1}) {
                        var pos = ScreenTooltips.POSITIONER.positionTooltip(width, height, x, y, tipWidth, tipHeight);
                        assertTrue(pos.x() >= 4 && pos.y() >= 4);
                        assertTrue(pos.x() + tipWidth + 4 <= width);
                        assertTrue(pos.y() + tipHeight + 4 <= height);
                    }
                }
            }
        }
    }

    @Test void tooltipPlacementFitsScaledWindowsAtAllEdges() {
        int[][] windows = {{640, 480}, {854, 480}, {1280, 720}, {1920, 1080}, {2560, 1440}};
        for (int[] window : windows) for (int scale = 1; scale <= 6; scale++) {
            int width = (window[0] + scale - 1) / scale;
            int height = (window[1] + scale - 1) / scale;
            if (width < 320 || height < 240) continue; // Minecraft's supported GUI scale minimum.
            for (int x : new int[]{0, width / 2, width - 1}) for (int y : new int[]{0, height / 2, height - 1}) {
                for (int tipWidth : new int[]{60, 180, 240}) for (int tipHeight : new int[]{10, 80, 170}) {
                    var position = ScreenTooltips.POSITIONER.positionTooltip(width, height, x, y, tipWidth, tipHeight);
                    assertTrue(position.x() >= 4 && position.y() >= 4);
                    assertTrue(position.x() + tipWidth + 4 <= width);
                    assertTrue(position.y() + tipHeight + 4 <= height);
                }
            }
            int left = (width - 176) / 2;
            int top = (height - 159) / 2;
            assertTrue(ScreenTooltips.contains(left + 126, top + 16, left + 126, top + 16, 18, 54));
            assertFalse(ScreenTooltips.contains(left + 144, top + 70, left + 126, top + 16, 18, 54));
        }
    }
}
