package net.frozenorb.qlib.protocol;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientClientStatus;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientCloseWindow;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.frozenorb.qlib.protocol.event.PlayerCloseInventoryEvent;
import net.frozenorb.qlib.protocol.event.PlayerOpenInventoryEvent;
import net.frozenorb.qlib.qLib;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

public class InventoryAdapter extends PacketListenerAbstract implements Listener {
    private static final Set<UUID> currentlyOpen = ConcurrentHashMap.newKeySet();

    // R3's scheduler compares only the target tick. Separate tasks scheduled for the
    // same tick may reorder a close and a subsequent open from one connection.
    private record Change(Player player, boolean open) {}
    private final java.util.Queue<Change> pending = new java.util.concurrent.ConcurrentLinkedQueue<>();

    public InventoryAdapter() {
        Bukkit.getScheduler().runTaskTimer(qLib.getInstance(), this::drain, 1L, 1L);
    }

    private void drain() {
        // Bound the work per tick even if a connection keeps adding packets.
        for (int i = 0; i < 4096; i++) {
            Change change = pending.poll();
            if (change == null) return;
            Player player = change.player;
            if (Bukkit.getPlayer(player.getUniqueId()) != player) continue;
            if (change.open && currentlyOpen.add(player.getUniqueId())) {
                Bukkit.getPluginManager().callEvent(new PlayerOpenInventoryEvent(player));
            } else if (!change.open && currentlyOpen.remove(player.getUniqueId())) {
                Bukkit.getPluginManager().callEvent(new PlayerCloseInventoryEvent(player));
            }
        }
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.isCancelled()) return;
        boolean open = event.getPacketType() == PacketType.Play.Client.CLIENT_STATUS;
        if (open) {
            if (new WrapperPlayClientClientStatus(event).getAction() !=
                    WrapperPlayClientClientStatus.Action.OPEN_INVENTORY_ACHIEVEMENT) return;
        } else if (event.getPacketType() != PacketType.Play.Client.CLOSE_WINDOW
                || new WrapperPlayClientCloseWindow(event).getWindowId() != 0) return;

        Player player = event.getPlayer();
        if (player == null) return;
        pending.add(new Change(player, open));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        currentlyOpen.remove(event.getPlayer().getUniqueId());
    }

    public static Set<UUID> getCurrentlyOpen() { return currentlyOpen; }
}
