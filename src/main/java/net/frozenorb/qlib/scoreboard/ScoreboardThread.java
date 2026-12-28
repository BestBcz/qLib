package net.frozenorb.qlib.scoreboard;

import net.frozenorb.qlib.qLib;
import org.bukkit.entity.Player;

public final class ScoreboardThread implements Runnable {

    @Override public void run() {
        for (Player online : qLib.getInstance().getServer().getOnlinePlayers()) {
            try {
                FrozenScoreboardHandler.updateScoreboard(online);
            } catch (RuntimeException e) {
                qLib.getInstance().getLogger().log(java.util.logging.Level.SEVERE, "Scoreboard update failed", e);
            }
        }
        org.bukkit.Bukkit.getScheduler().runTaskLater(qLib.getInstance(), this,
                Math.max(1, FrozenScoreboardHandler.getUpdateInterval()));
    }
}
