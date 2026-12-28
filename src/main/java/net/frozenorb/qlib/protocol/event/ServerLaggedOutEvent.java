package net.frozenorb.qlib.protocol.event;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

public class ServerLaggedOutEvent extends Event {

    private static final HandlerList handlerList = new HandlerList();

    private final int averagePing;

    public ServerLaggedOutEvent(int averagePing) {
        super(true);
        this.averagePing = averagePing;
    }

    public int getAveragePing() {
        return averagePing;
    }

    public HandlerList getHandlers() {
        return handlerList;
    }

    public static HandlerList getHandlerList() {
        return handlerList;
    }
}

