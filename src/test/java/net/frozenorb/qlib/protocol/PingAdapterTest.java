package net.frozenorb.qlib.protocol;

import java.util.UUID;
import org.junit.After;
import org.junit.Test;
import static org.junit.Assert.*;

public class PingAdapterTest {
    @Test public void lagThresholdAndAsyncSnapshotArePreserved() {
        assertFalse(LagCheck.shouldNotify(99, 99));
        assertFalse(LagCheck.shouldNotify(100, 29));
        assertTrue(LagCheck.shouldNotify(100, 30));
        assertFalse(LagCheck.shouldNotify(101, 30));
        var event = new net.frozenorb.qlib.protocol.event.ServerLaggedOutEvent(45);
        assertTrue(event.isAsynchronous());
        assertEquals(45, event.getAveragePing());
    }

    @After public void clear() { PingAdapter.clear(); }

    @Test public void keepAliveBelongsToThePlayerAndConnection() {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        Object old = new Object(), current = new Object();
        PingAdapter.sent(a, old, 42, 0);
        PingAdapter.sent(b, old, 42, 1_000_000);
        PingAdapter.sent(a, current, 42, 5_000_000);
        PingAdapter.reply(a, old, 42, 7_000_000, 1);
        PingAdapter.reply(a, current, 43, 8_000_000, 2);
        assertTrue(PingAdapter.getPing().isEmpty());
        PingAdapter.reply(a, current, 42, 17_000_000, 3);
        PingAdapter.reply(a, current, 42, 40_000_000, 4);
        assertEquals(Integer.valueOf(12), PingAdapter.getPing().get(a));
        assertEquals(Integer.valueOf(3), PingAdapter.getLastReply().get(a));
        assertFalse(PingAdapter.getPing().containsKey(b));
        PingAdapter.reply(b, old, 42, 21_000_000, 5);
        assertEquals(16, PingAdapter.getAveragePing());
    }
}
