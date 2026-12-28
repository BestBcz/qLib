package net.frozenorb.qlib.nametag;

import lombok.Getter;
import net.frozenorb.qlib.qLib;

import java.util.*;
import java.util.concurrent.*;

final class NametagThread implements Runnable
{
    @Getter private static final Map<NametagUpdate, Boolean> pendingUpdates = new ConcurrentHashMap<>();

    @Override public void run() {
        for (NametagUpdate update : pendingUpdates.keySet()) {
            if (pendingUpdates.remove(update) == null) continue;
            try {
                FrozenNametagHandler.applyUpdate(update);
            } catch (RuntimeException e) {
                qLib.getInstance().getLogger().log(java.util.logging.Level.SEVERE, "Nametag update failed", e);
            }
        }
        org.bukkit.Bukkit.getScheduler().runTaskLater(qLib.getInstance(), this,
                Math.max(1, FrozenNametagHandler.getUpdateInterval()));
    }
}
