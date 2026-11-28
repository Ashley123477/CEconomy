package com.ashley.ceconomy.trades;

import com.ashley.ceconomy.api.trade.InventorySellService;
import net.minecraft.world.item.*;
import org.junit.jupiter.api.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class InventoryValuationTest {
    @BeforeAll static void bootstrap() { TestSupport.ensureBootstrapped(); }
    private InventorySellService.Row row(int slot, int count, long price) {
        return new InventorySellService.Row(slot, new ItemStack(Items.DIAMOND, count), price,
                Math.multiplyExact(price, count), "Diamond");
    }
    @Test void overflowingCombinedValueKeepsQuantityAndIndividualStackValues() {
        var rows = new ArrayList<InventorySellService.Row>();
        for (int i = 0; i < 17; i++) rows.add(row(i, 64, TradeRow.MAX_PRICE));
        var display = new InventorySellService.Display(UUID.randomUUID(), rows, 100);
        assertEquals(1088, display.quantity());
        assertFalse(display.totalAvailable());
        assertEquals(-1, display.total());
        assertEquals(576_000_000_000_000_000L, display.rows().getFirst().total());
    }
    @Test void exactLongLimitAndEmptyInventoryAreAvailable() {
        long first = Long.MAX_VALUE / 2;
        var rows = List.of(new InventorySellService.Row(1, new ItemStack(Items.DIAMOND), first, first, "A"),
                new InventorySellService.Row(2, new ItemStack(Items.DIAMOND), first + 1, first + 1, "B"));
        var display = new InventorySellService.Display(UUID.randomUUID(), rows, 100);
        assertEquals(Long.MAX_VALUE, display.total()); assertTrue(display.totalAvailable());
        var empty = new InventorySellService.Display(UUID.randomUUID(), List.of(), 100);
        assertEquals(0, empty.total()); assertEquals(0, empty.quantity());
    }
    @Test void combinedDynamicValueIsIndependentOfStackTotalsAndDefensivelyCopiesRows() {
        var rows = new ArrayList<>(List.of(row(9, 64, 100)));
        var display = new InventorySellService.Display(UUID.randomUUID(), rows, 100, 4384);
        rows.clear();
        display.rows().getFirst().stack().setCount(1);
        assertEquals(4384, display.total()); assertEquals(64, display.quantity());
        assertEquals(6400, display.rows().getFirst().total());
        assertThrows(IllegalArgumentException.class,
                () -> new InventorySellService.Display(UUID.randomUUID(), List.of(), 100, -2));
    }
}
