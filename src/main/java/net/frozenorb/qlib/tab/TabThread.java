package net.frozenorb.qlib.tab;

import net.frozenorb.qlib.qLib;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public final class TabThread implements Runnable {
    @Override public void run() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            try {
                FrozenTabHandler.updatePlayer(player);
            } catch (RuntimeException error) {
                qLib.getInstance().getLogger().log(java.util.logging.Level.SEVERE, "Cannot update tab for " + player.getName(), error);
            }
        }
    }
}
