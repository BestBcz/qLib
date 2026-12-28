package net.frozenorb.qlib.util;

import org.bukkit.event.*;
import org.bukkit.plugin.RegisteredListener;
import org.junit.Test;
import static org.junit.Assert.*;

public class CancellationDetectorTest {
    public static class Chat extends Event implements Cancellable {
        static final HandlerList HANDLERS = new HandlerList();
        private boolean cancelled;
        public static HandlerList getHandlerList() { return HANDLERS; }
        public HandlerList getHandlers() { return HANDLERS; }
        public boolean isCancelled() { return cancelled; }
        public void setCancelled(boolean value) { cancelled = value; }
    }

    private static RegisteredListener listener() {
        return new RegisteredListener(new Listener() {}, (owner, event) -> ((Chat) event).setCancelled(true),
                EventPriority.NORMAL, null, false);
    }

    @Test public void preservesOtherPluginsAcrossInstallAndClose() throws Exception {
        var registered = listener();
        var later = listener();
        var list = Chat.HANDLERS;
        list.register(registered);
        assertSame(registered, list.getRegisteredListeners()[0]);
        var detector = new CancellationDetector<>(Chat.class);
        int[] cancels = {0};
        detector.addListener((plugin, event) -> cancels[0]++);
        try {
            list.register(later);
            Chat chat = new Chat();
            for (var listener : list.getRegisteredListeners()) listener.callEvent(chat);
            assertEquals(1, cancels[0]);
            list.unregister(registered.getListener());
            assertEquals(1, list.getRegisteredListeners().length);
            detector.close();
            detector.close();
            assertArrayEquals(new RegisteredListener[]{later}, list.getRegisteredListeners());
        } finally {
            detector.close();
            list.unregister(later);
            list.unregister(registered);
        }
    }
}
