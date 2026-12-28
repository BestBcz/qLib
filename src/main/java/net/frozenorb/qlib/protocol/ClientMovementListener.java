package net.frozenorb.qlib.protocol;

import com.github.retrooper.packetevents.PacketEvents;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

public final class ClientMovementListener implements Listener {
    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        apply(event.getPlayer());
    }

    public static void apply(Player player) {
        var version = PacketEvents.getAPI().getPlayerManager().getClientVersion(player);
        var connection = ((CraftPlayer) player).getHandle().playerConnection;
        if (connection != null && version != null) connection.setClientProtocol(version.getProtocolVersion());
    }
}
