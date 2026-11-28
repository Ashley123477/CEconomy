package com.ashley.ceconomy.trades;

import com.ashley.ceconomy.packet.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.*;
import org.junit.jupiter.api.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class TradeFinderPaginationTest {
    @BeforeAll static void bootstrap() { TestSupport.ensureBootstrapped(); }
    private final UUID session = UUID.randomUUID();
    private TradeGroups.Group group(Item item, int size) {
        var locations = new ArrayList<TradeDirectory.Entry>();
        for (int i = 0; i < size; i++) locations.add(new TradeDirectory.Entry("minecraft:overworld",
                new BlockPos(i, 64, 0), new ItemStack(item), 1, i, false));
        return new TradeGroups.Group(locations);
    }
    @Test void largeMarketHasBoundedOverviewAndCompletePagedLocations() {
        var all = List.of(group(Items.DIAMOND, 10000), group(Items.EMERALD, 7));
        var overview = TradeFindSnapshot.forPage(session, true, new TradeFindRequest(session, "", 0, 0), all);
        assertEquals(List.of(10000, 7), overview.locationTotals());
        assertEquals(6, overview.entries().size());
        var seen = new HashSet<BlockPos>();
        for (int page = 0; page < 3334; page++) {
            var response = TradeFindSnapshot.forPage(session, false, new TradeFindRequest(session, "", 0, 0, 0, page), all);
            var locations = TradeGroups.group(response.entries()).getFirst().locations();
            assertTrue(locations.size() <= 3);
            assertTrue(response.entries().size() <= 18);
            locations.forEach(e -> assertTrue(seen.add(e.pos())));
        }
        assertEquals(10000, seen.size());
    }
    @Test void pagesClampAfterRemovalAndExtremeRequestsCannotOverflow() {
        var all = List.of(group(Items.DIAMOND, 7));
        var last = TradeFindSnapshot.forPage(session, false, new TradeFindRequest(session, "", 0, 0, 0, Integer.MAX_VALUE), all);
        assertEquals(2, last.locationPage());
        assertEquals(6, last.entries().getFirst().pos().getX());
        var removed = TradeFindSnapshot.forPage(session, false, new TradeFindRequest(session, "", 0, Integer.MAX_VALUE, 5, Integer.MAX_VALUE), all);
        assertEquals(0, removed.page()); assertEquals(-1, removed.locationGroup());
        var empty = TradeFindSnapshot.forPage(session, false, new TradeFindRequest(session, "", 0, 0, 0, 1), List.of());
        assertTrue(empty.entries().isEmpty()); assertEquals(-1, empty.locationGroup());
    }
    @Test void everyItemPageIsBoundedAndMalformedSnapshotsReject() {
        var all = List.of(group(Items.DIAMOND, 10), group(Items.EMERALD, 10), group(Items.COAL, 10),
                group(Items.IRON_INGOT, 10), group(Items.GOLD_INGOT, 10), group(Items.PAPER, 10), group(Items.STONE, 10));
        var first = TradeFindSnapshot.forPage(session, false, new TradeFindRequest(session, "", 0, 0), all);
        assertEquals(18, first.entries().size()); assertEquals(7, first.total());
        var last = TradeFindSnapshot.forPage(session, false, new TradeFindRequest(session, "", 0, 1, 0, 3), all);
        assertEquals(1, last.entries().size()); assertEquals(9, last.entries().getFirst().pos().getX());
        assertThrows(IllegalArgumentException.class, () -> new TradeFindSnapshot(session, false, "", 0, 0, 1,
                all.getFirst().locations()));
        assertThrows(IllegalArgumentException.class, () -> new TradeFindSnapshot(session, false, "", 0, 0, 1,
                first.entries().subList(0, 3), List.of(1), 0, 0));
    }
    @Test void locationNavigationUsesExistingCoalescingAndCloseCancellation() {
        var queue = new TradeFinder.RequestQueue();
        queue.submit(new TradeFindRequest(session, "", 0, 0, 0, 1));
        assertEquals(1, queue.poll(100).locationPage());
        for (int i = 2; i < 100; i++) queue.submit(new TradeFindRequest(session, "", 0, 0, 0, i));
        assertNull(queue.poll(101)); assertEquals(99, queue.poll(103).locationPage());
        queue.submit(new TradeFindRequest(session, "", 0, 0, 0, 100));
        queue.clear(); assertNull(queue.poll(106));
    }

    @Test void staleLocationRepliesCannotReplaceNewNavigationAndClampedRepliesStillApply() {
        var all = List.of(group(Items.DIAMOND, 7));
        var overview = new TradeFindRequest(session, "", 0, 0);
        var first = new TradeFindRequest(session, "", 0, 0, 0, 0);
        var last = new TradeFindRequest(session, "", 0, 0, 0, 2);
        assertFalse(TradeFindSnapshot.forPage(session, false, overview, all).answers(first));
        assertFalse(TradeFindSnapshot.forPage(session, false, first, all).answers(last));
        assertFalse(TradeFindSnapshot.forPage(session, false, last, all).answers(overview));
        var beyond = new TradeFindRequest(session, "", 0, 0, 0, 100);
        assertTrue(TradeFindSnapshot.forPage(session, false, beyond, all).answers(beyond));
        assertTrue(TradeFindSnapshot.forPage(session, false, last, List.of()).answers(last));
        assertFalse(TradeFindSnapshot.forPage(session, false, overview, all)
                .answers(new TradeFindRequest(UUID.randomUUID(), "", 0, 0)));
    }

    @Test void locationRequestCodecPreservesNavigation() {
        var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            var request = new TradeFindRequest(session, "diamond", 2, 100, 5, Integer.MAX_VALUE);
            TradeFindRequest.STREAM_CODEC.encode(buffer, request);
            assertEquals(request, TradeFindRequest.STREAM_CODEC.decode(buffer));
        } finally { buffer.release(); }
    }
}
