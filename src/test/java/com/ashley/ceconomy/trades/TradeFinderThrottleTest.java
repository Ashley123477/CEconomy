package com.ashley.ceconomy.trades;

import com.ashley.ceconomy.packet.TradeFindRequest;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class TradeFinderThrottleTest {
    private final UUID session = UUID.randomUUID();
    private TradeFindRequest request(String query, int mode, int page) {
        return new TradeFindRequest(session, query, mode, page);
    }
    @Test void changingQueryFilterAndPageCannotBypassLimitAndLatestNavigationIsDelivered() {
        var queue = new TradeFinder.RequestQueue();
        var first = request("", 0, 0);
        queue.submit(first);
        assertSame(first, queue.poll(100));
        TradeFindRequest latest = null;
        for (int i = 0; i < 1000; i++) {
            latest = request("item" + i, i % 3, i);
            queue.submit(latest);
            assertNull(queue.poll(101));
        }
        assertNull(queue.poll(102));
        assertSame(latest, queue.poll(103));
        assertNull(queue.poll(106));
    }
    @Test void continuousRequestsDoNotPostponeDeliveryAndDuplicateRefreshesAreBounded() {
        var queue = new TradeFinder.RequestQueue();
        var request = request("diamond", 2, 1);
        int responses = 0;
        for (int tick = 0; tick < 30; tick++) {
            queue.submit(request);
            if (queue.poll(tick) != null) responses++;
        }
        assertEquals(10, responses);
        assertSame(request, queue.poll(30));
    }
    @Test void closingDiscardsPendingNavigationAndPreservesCooldownOnReopen() {
        var queue = new TradeFinder.RequestQueue();
        var request = request("", 0, 0);
        queue.submit(request); assertSame(request, queue.poll(0));
        queue.submit(request); queue.clear(); assertNull(queue.poll(3));
        queue.submit(request); assertNull(queue.poll(1));
        assertSame(request, queue.poll(3));
    }
}
