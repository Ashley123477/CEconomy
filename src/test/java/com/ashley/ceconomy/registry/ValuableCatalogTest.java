package com.ashley.ceconomy.registry;

import com.ashley.ceconomy.api.currency.CurrencyHelper;
import com.ashley.ceconomy.api.item.ValuableItem;
import com.ashley.ceconomy.api.item.ValuableItemHelper;
import com.ashley.ceconomy.packet.ValuableItemsPacket;
import com.ashley.ceconomy.packet.WalletWithdrawPacket;
import com.ashley.ceconomy.trades.TestSupport;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.*;
import java.lang.reflect.Proxy;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ValuableCatalogTest {
    private List<ValuableItem> previous;
    @BeforeAll static void bootstrap() { TestSupport.ensureBootstrapped(); }
    @BeforeEach void capture() { previous = ValuableItemReloadListener.getValuableItems(); }
    @AfterEach void restore() { ValuableItemReloadListener.setValuableItems(previous); }
    private static ValuableItem item(String key, long value) { return new ValuableItem(key, value, true); }

    @Test void invalidCatalogsKeepTheEntirePreviousSnapshot() {
        ValuableItemReloadListener.setValuableItems(List.of(item("minecraft:gold_nugget", 10)));
        var baseline = ValuableItemReloadListener.getValuableItems();
        List<List<ValuableItem>> invalid = List.of(
                List.of(item("minecraft:removed_item", 10)),
                List.of(item("bad key", 10)),
                List.of(item("minecraft:air", 10)),
                List.of(item("minecraft:gold_nugget", 0)),
                List.of(item("minecraft:gold_nugget", -1)),
                List.of(item(null, 10)),
                Arrays.asList((ValuableItem) null),
                List.of(item("minecraft:gold_nugget", 1), item("minecraft:gold_nugget", 2)),
                Collections.nCopies(ValuableItemReloadListener.MAX_ITEMS + 1, item("minecraft:gold_nugget", 1)));
        for (var candidate : invalid) {
            assertThrows(RuntimeException.class, () -> ValuableItemReloadListener.setValuableItems(candidate));
            assertSame(baseline, ValuableItemReloadListener.getValuableItems());
            assertEquals(10, ValuableItemHelper.getItemValue(Items.GOLD_NUGGET).getValue());
        }
    }

    @Test void catalogIsSortedImmutableAndIndependentOfTheInputList() {
        var input = new ArrayList<>(List.of(item("minecraft:diamond", 100), item("minecraft:gold_nugget", 10)));
        ValuableItemReloadListener.setValuableItems(input);
        input.clear();
        var published = ValuableItemReloadListener.getValuableItems();
        assertEquals("minecraft:gold_nugget", published.getFirst().getItemKey());
        assertThrows(UnsupportedOperationException.class, published::clear);
        assertEquals(100, ValuableItemHelper.getItemValue(Items.DIAMOND).getValue());
        ValuableItemReloadListener.setValuableItems(List.of());
        assertEquals(2, published.size());
        assertNull(ValuableItemHelper.getItemValue(Items.DIAMOND));
    }

    @Test void unreadableResourceRejectsReloadWithoutReplacingTheCatalog() {
        ValuableItemReloadListener.setValuableItems(List.of(item("minecraft:gold_nugget", 10)));
        var baseline = ValuableItemReloadListener.getValuableItems();
        ResourceManager resources = (ResourceManager) Proxy.newProxyInstance(ResourceManager.class.getClassLoader(),
                new Class<?>[]{ResourceManager.class}, (proxy, method, args) -> {
                    if (method.getName().equals("listResources")) return Map.of(
                            net.minecraft.resources.ResourceLocation.withDefaultNamespace("valuable/broken.json"),
                            new net.minecraft.server.packs.resources.Resource(null, () -> {
                                throw new java.io.IOException("broken resource");
                            }));
                    throw new UnsupportedOperationException(method.getName());
                });
        assertThrows(IllegalArgumentException.class, () -> new ValuableItemReloadListener().prepare(resources, null));
        assertSame(baseline, ValuableItemReloadListener.getValuableItems());
    }

    @Test void withdrawalCodecPreservesStableItemAndQuotedValue() {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        var encoded = new FriendlyByteBuf(Unpooled.buffer());
        try {
            WalletWithdrawPacket.encode(buf, new WalletWithdrawPacket("minecraft:gold_nugget", 125, 576));
            var decoded = new WalletWithdrawPacket(buf);
            WalletWithdrawPacket.encode(encoded, decoded);
            assertEquals("minecraft:gold_nugget", encoded.readUtf(100));
            assertEquals(125, encoded.readLong());
            assertEquals(576, encoded.readInt());
            assertFalse(encoded.isReadable());
        } finally { buf.release(); encoded.release(); }
    }

    @Test void catalogPacketOwnsItsSnapshotAndRejectsInvalidSizes() {
        var input = new ArrayList<>(List.of(item("minecraft:gold_nugget", 10)));
        var packet = new ValuableItemsPacket(input);
        input.clear();
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            ValuableItemsPacket.encode(buf, packet);
            assertEquals(1, buf.readInt());
            assertEquals("minecraft:gold_nugget", buf.readUtf(100));
            for (int invalid : new int[]{-1, ValuableItemReloadListener.MAX_ITEMS + 1}) {
                buf.clear(); buf.writeInt(invalid);
                assertThrows(IllegalArgumentException.class, () -> new ValuableItemsPacket(buf));
            }
        } finally { buf.release(); }
    }

    @Test void fullCurrencyFormattingPreservesEveryLongDigit() {
        for (long value : new long[]{9_007_199_254_740_993L, Long.MAX_VALUE}) {
            String expected = new java.text.DecimalFormat("#,###").format(value);
            assertTrue(CurrencyHelper.formatCurrency(value, true).getString().startsWith(expected));
        }
    }
}
