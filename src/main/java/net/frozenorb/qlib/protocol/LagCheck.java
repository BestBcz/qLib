package net.frozenorb.qlib.protocol;

import net.frozenorb.qlib.protocol.event.ServerLaggedOutEvent;
import net.frozenorb.qlib.qLib;
import net.frozenorb.qlib.util.PlayerUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

public class LagCheck extends BukkitRunnable {
    @Override public void run() {
        var online = Bukkit.getOnlinePlayers();
        if (online.size() < 100) return;
        int lagging = 0;
        for (Player player : online) {
            if (PlayerUtils.isLagging(player)) lagging++;
        }
        if (shouldNotify(online.size(), lagging)) {
            // Read Bukkit state on the main thread and retain the asynchronous event contract.
            var event = new ServerLaggedOutEvent(PingAdapter.getAveragePing());
            Bukkit.getScheduler().runTaskAsynchronously(qLib.getInstance(),
                    () -> Bukkit.getPluginManager().callEvent(event));
        }
    }

    static boolean shouldNotify(int online, int lagging) {
        return online >= 100 && lagging * 100L >= online * 30L;
    }
}
